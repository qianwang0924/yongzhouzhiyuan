"""Private library end-to-end checks in the dedicated verification database."""
import json
import runpy
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe
from urllib.error import HTTPError
from urllib.request import Request, urlopen


helpers = runpy.run_path(str(Path(__file__).with_name("test-s3-runs-api.py")))
Client, ROOT, N, PASSWORD, role = (helpers[key] for key in ("Client", "ROOT", "N", "PASSWORD", "role"))
make_account, department, create_org = (helpers[key] for key in ("make_account", "department", "create_org"))
png = helpers["h"]["png"]
RES = "/edu/resources"
BASE = "http://127.0.0.1:48080/admin-api"
MISSING, CONFLICT, BAD_FOLDER = 1_090_001_000, 1_090_001_002, 1_090_008_001


def raw(client, url, payload=None, mime=None):
    headers = {"tenant-id": str(client.tenant), "Authorization": "Bearer " + client.token}
    if mime:
        headers["Content-Type"] = mime
    return urlopen(Request(BASE + url, data=payload, headers=headers), timeout=20)


def upload(client, url, files, expect=0):
    fence = "education-resource-check-" + N
    parts = [f'--{fence}\r\nContent-Disposition: form-data; name="files"; filename="{name}"\r\n'
             'Content-Type: application/octet-stream\r\n\r\n'.encode() + content + b"\r\n" for name, content in files]
    with raw(client, url, b"".join(parts) + f"--{fence}--\r\n".encode(), "multipart/form-data; boundary=" + fence) as response:
        result = json.load(response)
    assert result["code"] == expect, result
    return result.get("data")


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    menus = admin.call("/system/menu/list")
    ids = {row["permission"]: row["id"] for row in menus if row.get("permission")}
    ids["courses"] = next(row["id"] for row in menus if row.get("path") == "/courses" and row["parentId"] == 0)
    teacher_permissions = ("courses", "edu:workspace:teaching", "edu:course:list", "edu:course:query", "edu:course:add",
                           "edu:course:team", "edu:resource:personal", "edu:course:resources", "edu:course:resources-edit")
    teacher_role = role(admin, ids, "resowner", teacher_permissions)
    reader_role = role(admin, ids, "resreader", ("courses", "edu:course:list", "edu:course:query",
                                                "edu:resource:personal", "edu:course:resources"))
    dept = department(admin, "私有资源学院 " + N)
    college = create_org(admin, "COLLEGE", "ResourceCollege", deptId=dept)
    admin.call("/edu/scopes/org/grant", {"roleId": teacher_role, "permission": "edu:course:add", "collegeId": college})
    name, secret, _ = make_account(admin, "resowner", dept, (teacher_role,))
    viewer_name, viewer_pw, viewer_id = make_account(admin, "resviewer", dept, (reader_role,))
    teacher, viewer = Client().login(name, secret), Client().login(viewer_name, viewer_pw)
    course_name = "教学资源建设 " + N
    course = teacher.call("/edu/courses", {"collegeId": college, "name": course_name})
    course_query = f"?courseId={course}"
    assert teacher.call("/edu/courses/get?id=" + str(course))["actions"].count("edu:course:resources") == 1
    assert viewer.call(RES)["entries"]["total"] == 0
    viewer.call(RES + course_query, expect=MISSING)
    teacher.call(f"/edu/courses/team?id={course}", {"userId": viewer_id, "identity": "ASSISTANT"}, method="PUT")
    assert viewer.call(RES + course_query)["editable"] is False
    viewer.call(RES + "/folders" + course_query, {"name": "无编辑权限"}, expect=403)

    root = teacher.call(RES + "/folders", {"name": "我的课件"})["id"]
    sub = teacher.call(RES + "/folders", {"name": "第一单元", "parentId": root})["id"]
    teacher.call(RES + "/move", {"ids": [root], "parentId": sub}, method="PUT", expect=BAD_FOLDER)
    teacher.call(RES, {"ids": [root]}, method="DELETE", expect=BAD_FOLDER)
    guide = b"Lab guide\nFirst exercise\n"
    first, second = upload(teacher, RES + f"/upload?parentId={sub}",
                           [("guide.png", png()), ("instructions.txt", guide)])
    assert first["mediaType"] == "image/png" and second["mediaType"] == "text/plain"
    assert "storageKey" not in first and "url" not in second
    assert teacher.call(RES + "?keyword=instructions")["entries"]["list"][0]["id"] == second["id"]
    viewer.call(RES + f"/content?id={second['id']}", expect=MISSING)
    teacher.call(RES + f"/content?id={second['id']}&courseId={course}", expect=MISSING)
    with raw(teacher, RES + f"/content?id={second['id']}&preview=true") as response:
        assert response.headers.get_content_type() == "text/plain" and response.read() == guide
        assert "no-store" in response.headers["Cache-Control"]
    upload(teacher, RES + f"/upload?parentId={sub}",
           [("rollback.txt", guide), ("instructions.txt", guide)], expect=CONFLICT)
    assert teacher.call(RES + "?keyword=rollback")["entries"]["total"] == 0
    teacher.call(RES + f"/rename?id={second['id']}", {"name": "first-lab.txt"}, method="PUT")
    teacher.call(RES + "/move", {"ids": [first["id"], second["id"]]}, method="PUT")
    assert teacher.call(RES + f"?folderId={sub}")["entries"]["total"] == 0

    course_folder = teacher.call(RES + "/folders" + course_query, {"name": "实验资料"})["id"]
    copied = teacher.call(RES + "/copy" + course_query, {"ids": [second["id"]], "parentId": course_folder})[0]
    assert copied["id"] != second["id"]
    teacher.call(RES, {"ids": [second["id"]]}, method="DELETE")
    with raw(viewer, RES + f"/content?courseId={course}&id={copied['id']}") as response:
        assert response.read() == guide and response.headers["Content-Disposition"].startswith("attachment")
    teacher.call("/edu/courses/team?id=" + str(course) + "&userId=" + str(viewer_id), method="DELETE")
    viewer.call(RES + f"/content?courseId={course}&id={copied['id']}", expect=MISSING)
    try:
        urlopen(BASE + "/infra/file/-1/get/unavailable", timeout=10)
        raise AssertionError("private storage must be absent from public file access")
    except HTTPError as error:
        assert error.code == 404
    print("PASS nested libraries, cycle prevention, atomic batch upload, lookup, private reads, copy and live revocation")

    package = admin.call("/system/tenant-package/create", {
        "name": "资源隔离 " + N, "status": 0, "menuIds": [ids[key] for key in teacher_permissions]})
    foreign_user, foreign_pw = "resforeign" + N, token_urlsafe(10)
    tenant = admin.call("/system/tenant/create", {"name": "资源租户 " + N, "contactName": "隔离验收", "status": 0,
        "packageId": package, "accountCount": 10, "username": foreign_user, "password": foreign_pw,
        "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    foreign = Client(tenant).login(foreign_user, foreign_pw)
    assert foreign.call(RES)["entries"]["total"] == 0
    foreign.call(RES + course_query, expect=MISSING)
    foreign.call(RES + f"/content?id={first['id']}", expect=MISSING)
    print("PASS independent tenant cannot see or download resources")

    (ROOT / "resources-browser-fixture.json").write_text(json.dumps({
        "teacher": name, "password": secret, "course": course_name, "courseId": course
    }, ensure_ascii=False), encoding="utf-8")
    for client in (teacher, viewer, foreign, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
