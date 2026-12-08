"""Compatibility and actual authorization checks for unified local administration."""
import json
import runpy
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor

h = runpy.run_path(str(Path(__file__).with_name("test-s3-runs-api.py")))
ROOT, Client, N, PASSWORD = (h[k] for k in ("ROOT", "Client", "N", "PASSWORD"))


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    dept = h["department"](admin, "统一学院 " + N)
    office_dept = h["department"](admin, "统一教研室 " + N, dept)
    college = h["create_org"](admin, "COLLEGE", "LegacyCollege", deptId=dept)
    office = h["create_org"](admin, "OFFICE", "LegacyOffice", deptId=office_dept, collegeId=college)
    assert admin.call(f"/edu/org/COLLEGE/get?id={college}")["name"] == "统一学院 " + N
    form = admin.call(f"/system/dept/get?id={dept}")
    form["name"] = "统一学院更名 " + N
    admin.call("/system/dept/update", form, "PUT")
    assert admin.call(f"/edu/org/COLLEGE/get?id={college}")["name"] == form["name"]
    admin.call(f"/system/dept/delete?id={office_dept}", method="DELETE", expect=1_090_002_002)
    admin.call("/system/dept/delete-list?ids=" + str(office_dept), method="DELETE", expect=1_090_002_002)
    wrong = admin.call(f"/system/dept/get?id={office_dept}")
    wrong["parentId"] = 0
    admin.call("/system/dept/update", wrong, "PUT", expect=1_090_002_003)
    assert admin.call(f"/system/dept/get?id={office_dept}")["parentId"] == dept

    menu = {m["permission"]: m["id"] for m in admin.call("/system/menu/list") if m.get("permission")}
    role = h["role"](admin, menu, "unifiedro", ("edu:profile:list", "edu:org:list"))
    account, secret, uid = h["make_account"](admin, "unifiedteacher", office_dept, (role,))
    teacher = admin.call("/edu/profiles/TEACHER/create", {
        "userId": uid, "collegeId": college, "unitId": office, "code": "STAFF-" + N, "title": "讲师"})
    h["make_account"](admin, "unifiedother", dept, ())
    assert [m["id"] for m in admin.call(f"/edu/profiles/TEACHER/page?userId={uid}")["list"]] == [teacher]
    admin.call(f"/edu/profiles/TEACHER/update?id={teacher}", {"code": "STAFF-NEW-" + N, "title": "副教授"}, "PUT")
    assert admin.call(f"/edu/profiles/TEACHER/get?id={teacher}")["code"] == "STAFF-NEW-" + N

    term = {"name": "统一学期 " + N, "startsAt": "2054-09-01", "endsAt": "2055-01-31"}
    with ThreadPoolExecutor(max_workers=2) as workers:
        identifiers = list(workers.map(lambda suffix: admin.call("/edu/calendar/semesters/create",
                           dict(term, name=term["name"] + suffix)), ("甲", "乙")))
    records = [admin.call(f"/edu/calendar/semesters/get?id={i}") for i in identifiers]
    assert records[0]["academicYearId"] == records[1]["academicYearId"]
    parent = records[0]["academicYearId"]
    assert admin.call(f"/edu/calendar/years/get?id={parent}")["name"] == "2054-2055学年"
    reader = Client().login(account, secret)
    assert reader.call(f"/edu/profiles/TEACHER/page?userId={uid}")["total"] == 0
    admin.call("/edu/scopes/org/grant", {"roleId": role, "permission": "edu:profile:list", "collegeId": college})
    assert reader.call(f"/edu/profiles/TEACHER/page?userId={uid}")["total"] == 1
    reader.call("/edu/calendar/semesters/create", term, expect=403)
    menus = admin.call("/system/menu/list")
    assert next(m for m in menus if m.get("component") == "edu/organization/index")["name"] == "组织架构"
    assert next(m for m in menus if m.get("component") == "edu/calendar/index")["name"] == "学期管理"
    (ROOT / "unified-browser-fixture.json").write_text(json.dumps({
        "username": account, "teacherId": teacher, "department": form["name"],
        "termName": term["name"], "staffCode": "STAFF-NEW-" + N
    }, ensure_ascii=False), encoding="utf-8")
    reader.call("/system/auth/logout", method="POST")
    admin.call("/system/auth/logout", method="POST")
    print("PASS unified management: department canonical names, retained IDs, reference guards, user-scoped teacher data, semester auto-parent concurrency and native RBAC")


if __name__ == "__main__":
    main()
