"""Live course, brand, and scoped management-overview checks against the verify instance."""
import json
import runpy
import struct
import zlib
from pathlib import Path
from urllib.request import Request, urlopen

helpers = runpy.run_path(str(Path(__file__).with_name("test-profiles-api.py")))
Client = helpers["Client"]
ROOT = helpers["ROOT"]
NONCE = helpers["NONCE"]
SEED_PASSWORD = helpers["SEED_PASSWORD"]
make_account = helpers["make_account"]
department = helpers["department"]
assign_menu = helpers["assign_menu"]
create_org = helpers["create_org"]
COURSES = "/edu/courses"
READ = ("list", "query", "add", "edit", "copy", "archive", "team", "favorite")


def descendants(roots):
    for item in roots:
        yield item
        yield from descendants(item.get("children") or [])


def owner_role(admin, menus, root, workspace, suffix, actions):
    rid = admin.call("/system/role/create", {
        "name": "课程验证 " + suffix + " " + NONCE, "code": suffix + NONCE, "sort": 99, "status": 0
    })
    assign_menu(admin, {"id": rid, "menuIds": list({root, workspace, menus["edu:course:list"]}
                                                 | {menus["edu:course:" + action] for action in actions})})
    return rid


def png():
    head = struct.pack(">2I5B", 1, 1, 8, 2, 0, 0, 0)

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(b"\x00\x24\x57\xb7")) + chunk(b"IEND", b"")


def upload(client, id):
    fence = "edu-course-" + NONCE
    body = (f"--{fence}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"cover.png\"\r\n"
            "Content-Type: image/png\r\n\r\n").encode() + png() + f"\r\n--{fence}--\r\n".encode()
    request = Request(f"http://127.0.0.1:48080/admin-api{COURSES}/cover?id={id}", data=body, headers={
        "Content-Type": "multipart/form-data; boundary=" + fence, "tenant-id": str(client.tenant),
        "Authorization": "Bearer " + client.token
    })
    with urlopen(request, timeout=20) as response:
        return json.load(response)


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", SEED_PASSWORD)
    with urlopen("http://127.0.0.1:48080/admin-api/edu/brand/public", timeout=10) as response:
        public = json.load(response)
    assert public["code"] == 0 and public["data"]["name"], public
    brand = public["data"]
    try:
        updated = dict(brand, name="教学验收-" + NONCE, school="验收学校", color="#2954A4")
        admin.call("/edu/brand", updated, method="PUT")
        assert Client().call("/edu/brand/public") == updated
        admin.call("/edu/brand", dict(updated, logo="//third-party.invalid/mark"), method="PUT", expect=400)
    finally:
        admin.call("/edu/brand", brand, method="PUT")
    menu_rows = admin.call("/system/menu/list")
    menus = {row["permission"]: row["id"] for row in menu_rows if row.get("permission")}
    root = next(row["id"] for row in menu_rows if row.get("path") == "/courses")
    settings = next(row["id"] for row in menu_rows if row.get("path") == "/platform-settings")
    raw_menu = {row["id"]: row for row in menu_rows}
    assert raw_menu[9]["parentId"] == settings and raw_menu[10]["parentId"] == settings
    assert raw_menu[4]["parentId"] == 1 and raw_menu[5]["parentId"] == 1
    native_trees = {item["path"]: item for item in descendants(admin.call("/system/auth/get-permission-info")["menus"])}
    assert native_trees["/erp"]["visible"] is False and native_trees["/mall"]["visible"] is False
    assert native_trees["/system/dict"]["visible"] is True
    print("PASS public brand, authorized updates, safe image URL, original user/role menu IDs, and unrelated modules hidden")

    dep_a = department(admin, "课程学院 A " + NONCE)
    dep_b = department(admin, "课程学院 B " + NONCE)
    college_a = create_org(admin, "COLLEGE", "CourseCollegeA", deptId=dep_a)
    college_b = create_org(admin, "COLLEGE", "CourseCollegeB", deptId=dep_b)
    maj_a = create_org(admin, "MAJOR", "CourseMajorA", collegeId=college_a)
    creator_id = owner_role(admin, menus, root, menus["edu:workspace:teaching"], "coursecreator", READ)
    helper_id = owner_role(admin, menus, root, menus["edu:workspace:teaching"], "coursehelper", ("list", "query", "edit"))
    admin.call("/edu/scopes/org/grant", {"roleId": creator_id, "permission": "edu:course:add", "collegeId": college_a})
    admin.call("/edu/scopes/org/grant", {"roleId": creator_id, "permission": "edu:org:stats", "collegeId": college_a}, expect=1_090_001_005)
    uname, secret, uid = make_account(admin, "s3teacher", dep_a, (creator_id,))
    tname, tsecret, tid = make_account(admin, "s3helper", dep_a, (helper_id,))
    teacher = Client().login(uname, secret)
    helper = Client().login(tname, tsecret)
    assert teacher.call("/edu/management/overview").get("organizations") is None
    default = {"collegeId": college_a, "majorId": maj_a, "code": "net-" + NONCE, "name": "路由与交换技术 " + NONCE,
               "description": "验证课程简介", "category": "专业核心", "credits": 4.0, "hours": 72, "tags": "路由,交换"}
    teacher.call(COURSES, dict(default, collegeId=college_b), expect=403)
    course = teacher.call(COURSES, default)
    teacher.call(COURSES, default, expect=1_090_001_002)
    assert teacher.call(COURSES + f"/get?id={course}")["ownerId"] == uid
    assert teacher.call(COURSES + "/page?view=MINE")["total"] == 1
    choices = teacher.call(COURSES + "/filters")
    assert set(choices["colleges"]) == {str(college_a)} and set(choices["majors"]) == {str(maj_a)}
    assert not teacher.call(COURSES + f"/filters?collegeId={college_b}")["majors"]
    assert teacher.call("/edu/management/overview")["courses"]["total"] == 1
    assert helper.call(COURSES + "/page")["total"] == 0
    helper.call(COURSES + f"/get?id={course}", expect=1_090_001_000)
    teacher.call(COURSES + "/team?id=" + str(course), {"userId": tid, "identity": "ASSISTANT"}, method="PUT")
    assert helper.call(COURSES + "/page")["total"] == 1
    helper.call(COURSES + f"?id={course}", default, method="PUT", expect=1_090_001_000)
    teacher.call(COURSES + "/team?id=" + str(course), {"userId": tid, "identity": "CONTRIBUTOR"}, method="PUT")
    helper.call(COURSES + f"?id={course}", dict(default, description="协作编辑"), method="PUT")
    assert teacher.call(COURSES + f"/get?id={course}")["description"] == "协作编辑"
    teacher.call(COURSES + f"/team?id={course}&userId={tid}", method="DELETE")
    helper.call(COURSES + f"/get?id={course}", expect=1_090_001_000)
    print("PASS custom-role create, matching college scope, course membership, assistant restrictions, and immediate removal")

    cover = upload(teacher, course)
    assert cover["code"] == 0, cover
    assert teacher.call(COURSES + f"/get?id={course}")["coverUrl"] == cover["data"]
    teacher.call(COURSES + f"/favorite?id={course}&favorite=true", method="PUT")
    assert teacher.call(COURSES + "/page?view=FAVORITE")["total"] == 1
    teacher.call(COURSES + f"/favorite?id={course}&favorite=false", method="PUT")
    assert teacher.call(COURSES + "/page?view=FAVORITE")["total"] == 0
    teacher.call(COURSES + f"/favorite?id={course}&favorite=true", method="PUT")
    teacher.call(COURSES + f"/state?id={course}&status=2", method="PUT")
    teacher.call(COURSES + f"?id={course}", default, method="PUT", expect=1_090_001_003)
    copy = teacher.call(COURSES + f"/copy?id={course}", {"code": "copy-" + NONCE, "name": "课程副本 " + NONCE})
    clone = teacher.call(COURSES + f"/get?id={copy}")
    assert clone["status"] == 0 and clone["coverUrl"] == cover["data"] and not clone["favorite"]
    assert len(teacher.call(COURSES + f"/team?id={copy}")) == 1
    teacher.call(COURSES + f"/owner?id={copy}&userId={tid}", method="PUT")
    teacher.call(COURSES + f"/get?id={copy}", expect=1_090_001_000)
    assert helper.call(COURSES + f"/get?id={copy}")["ownerId"] == tid
    print("PASS cover upload, persistent personal stars, irreversible archival, metadata copy, and owner reassignment")

    path = ROOT / "course-browser-fixture.json"
    path.write_text(json.dumps({"username": uname, "password": secret, "course": default["name"],
                               "college": "CourseCollegeA " + NONCE, "courseCode": default["code"]}, ensure_ascii=False), encoding="utf-8")
    for client in (helper, teacher, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
