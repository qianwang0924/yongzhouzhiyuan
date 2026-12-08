"""Exercise academic planning, native department scopes and Excel export in edu_verify."""
import io
import json
import re
import runpy
import zipfile
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe
from urllib.request import Request, urlopen

h = runpy.run_path(str(Path(__file__).with_name("test-s3-runs-api.py")))
ROOT, Client, N, PASSWORD = (h[key] for key in ("ROOT", "Client", "N", "PASSWORD"))
PATH = "/edu/teaching-tasks"
MISSING, STATE, CONFLICT, INVALID, STALE, UNASSIGNED, REASON = (
    1_090_001_000, 1_090_001_003, 1_090_010_000, 1_090_010_001, 1_090_010_002, 1_090_010_003, 1_090_010_004)


def action(client, name, identifier, revision, expect=0, reason=None):
    return client.call(f"{PATH}/{name}?id={identifier}", {"revision": revision, "reason": reason}, "PUT", expect=expect)


def scoped_role(admin, menus, name, dept_scope, dept_ids, actions):
    keys = tuple("edu:teaching-task:" + key for key in actions)
    role = h["role"](admin, menus, name, keys)
    admin.call("/system/permission/assign-role-data-scope",
               {"roleId": role, "dataScope": dept_scope, "dataScopeDeptIds": dept_ids})
    return role


def organization(admin, kind, name, **fields):
    return admin.call(f"/edu/org/{kind}/create", {"name": f"{name} {N}", **fields})


def export(client, semester):
    request = Request(f"http://127.0.0.1:48080/admin-api{PATH}/export?semesterId={semester}",
                      headers={"tenant-id": str(client.tenant), "Authorization": "Bearer " + client.token})
    with urlopen(request, timeout=20) as response, zipfile.ZipFile(io.BytesIO(response.read())) as book:
        return "".join(book.read(name).decode("utf-8") for name in book.namelist()
                       if name.startswith("xl/worksheets/sheet") or name == "xl/sharedStrings.xml")


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    menus = {row["permission"]: row["id"] for row in admin.call("/system/menu/list") if row.get("permission")}
    faculty = h["department"](admin, "开课学院 " + N)
    dept_a = h["department"](admin, "网络教研室 " + N, faculty)
    dept_b = h["department"](admin, "软件教研室 " + N, faculty)
    college = organization(admin, "COLLEGE", "开课学院", deptId=faculty)
    office_a = organization(admin, "OFFICE", "网络教研室", deptId=dept_a, collegeId=college)
    office_b = organization(admin, "OFFICE", "软件教研室", deptId=dept_b, collegeId=college)
    major = organization(admin, "MAJOR", "计算机网络", collegeId=college)
    used = {row["entryYear"] for row in admin.call("/edu/org/GRADE/page?pageSize=200")["list"]}
    grade = organization(admin, "GRADE", "网络验收", entryYear=next(y for y in range(8299, 8000, -1) if y not in used))
    target = organization(admin, "ADMIN_CLASS", "网络技术1班", majorId=major, gradeLevelId=grade)
    another = organization(admin, "ADMIN_CLASS", "网络技术2班", majorId=major, gradeLevelId=grade)
    term = h["term"](admin, "T", "2027-09-01", "2028-01-31")
    next_term = h["term"](admin, "U", "2028-02-01", "2028-07-31")
    title = "学期任务 网络互联 " + N
    browser_title = "浏览器验收 网络基础 " + N
    course = admin.call("/edu/standard-courses", {"name": title, "referenceHours": 64})
    browser_course = admin.call("/edu/standard-courses", {"name": browser_title, "referenceHours": 48})

    def teacher(prefix, dept_id, office_id):
        _, _, uid = h["make_account"](admin, prefix, dept_id, ())
        code = "PLAN-" + prefix + "-" + N
        identifier = admin.call("/edu/profiles/TEACHER/create",
                                {"collegeId": college, "unitId": office_id, "userId": uid, "code": code})
        return identifier, code

    primary, staff_code = teacher("planlead", dept_a, office_a)
    assistant, _ = teacher("planco", dept_a, office_a)
    outsider, _ = teacher("planother", dept_b, office_b)

    planner_role = scoped_role(admin, menus, "planedit", 3, [], ("query", "edit", "submit", "export"))
    broad_role = scoped_role(admin, menus, "planbroad", 1, [], ("query",))
    review_role = scoped_role(admin, menus, "planreview", 4, [], ("query", "review"))
    other_role = scoped_role(admin, menus, "planother", 3, [], ("query", "review"))
    person_role = scoped_role(admin, menus, "personplan", 5, [], ("query",))
    planner_name, planner_pass, _ = h["make_account"](admin, "planeditor", dept_a, (planner_role, broad_role))
    lead_name, lead_pass, _ = h["make_account"](admin, "planreview", faculty, (review_role,))
    peer_name, peer_pass, _ = h["make_account"](admin, "planpeer", dept_b, (other_role,))
    self_name, self_pass, _ = h["make_account"](admin, "planperson", dept_a, (person_role,))
    planner = Client().login(planner_name, planner_pass)
    reviewer = Client().login(lead_name, lead_pass)
    peer = Client().login(peer_name, peer_pass)
    personal = Client().login(self_name, self_pass)

    form = {"semesterId": term, "standardCourseId": course, "unitId": office_a, "adminClassId": target,
            "weeklyHours": 4, "plannedHours": 64, "startWeek": 1, "endWeek": 16, "remark": "4节，64课时"}
    assert planner.call(f"{PATH}/options?kind=TEACHER&edit=true&unitId={office_a}&keyword={staff_code}")[0]["id"] == primary
    planner.call(f"{PATH}/options?kind=TEACHER&edit=true&unitId={office_b}", expect=403)
    planner.call(PATH, dict(form, unitId=office_b), expect=403)
    planner.call(PATH, dict(form, teacherIds=[primary, primary]), expect=INVALID)
    planner.call(PATH, dict(form, teacherIds=[outsider]), expect=INVALID)
    planner.call(PATH, dict(form, endWeek=30), expect=INVALID)
    identifier = planner.call(PATH, form)
    assert [row["id"] for row in planner.call(PATH + f"?semesterId={term}&unassigned=true")["list"]] == [identifier]
    planner.call(PATH, form, expect=CONFLICT)
    action(planner, "submit", identifier, 1, UNASSIGNED)
    other = admin.call(PATH, dict(form, unitId=office_b, adminClassId=another, teacherIds=[outsider]))
    separate = admin.call(PATH, dict(form, semesterId=next_term, teacherIds=[primary]))
    assert personal.call(PATH + f"?semesterId={term}")["total"] == 0
    assert [row["id"] for row in peer.call(PATH + f"?semesterId={term}")["list"]] == [other]
    assert [row["id"] for row in planner.call(PATH + f"?semesterId={next_term}")["list"]] == [separate]
    assert reviewer.call(PATH + f"?semesterId={term}&collegeId={college}&majorId={major}&gradeId={grade}")["total"] == 2
    assert reviewer.call(PATH + f"?semesterId={term}&officeId={office_a}")["total"] == 1
    assert reviewer.call(PATH + f"?semesterId={term}&adminClassId={target}")["total"] == 1
    planner.call(PATH + f"?id={other}", dict(form, unitId=office_b, revision=1), expect=MISSING)
    assert re.fullmatch(r"PLAN-[0-9A-F]{20}", planner.call(PATH + f"?semesterId={term}&officeId={office_a}")["list"][0]["code"])

    update = dict(form, teacherIds=[primary, assistant], revision=1)
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda _: planner.call(PATH + f"?id={identifier}", update,
                                                          expect=(0, STALE)), range(2)))
    assert results.count(identifier) == 1
    action(planner, "submit", identifier, 2)
    action(peer, "approve", identifier, 3, MISSING)
    action(planner, "approve", identifier, 3, 403)
    action(reviewer, "return", identifier, 3, REASON)
    action(reviewer, "return", identifier, 3, reason="核对计划总课时")
    planner.call(PATH + f"?id={identifier}", dict(update, revision=4, remark="17—18周，核对后保留",
                                                  plannedHours=48, startWeek=17, endWeek=18,
                                                  weeklyHours=None))
    action(planner, "submit", identifier, 5)
    action(reviewer, "approve", identifier, 6)
    planner.call(PATH + f"?id={identifier}", dict(update, revision=7), expect=STATE)
    record = reviewer.call(PATH + f"?semesterId={term}&status=2")["list"][0]
    assert record["teacherIds"] == [primary, assistant] and record["plannedHours"] == 48 and record.get("weeklyHours") is None
    assert reviewer.call(PATH + f"?semesterId={term}&unassigned=true")["total"] == 0
    history = planner.call(PATH + f"/history?id={identifier}&pageSize=20")["list"]
    assert [row["revision"] for row in history] == [7, 6, 5, 4, 3, 2, 1]
    assert history[3]["reason"] == "核对计划总课时"
    assert history[-1]["snapshot"]["remark"] == "4节，64课时" and history[-1]["snapshot"]["teacherIds"] == []
    peer.call(PATH + f"/history?id={identifier}", expect=MISSING)
    admin.call(PATH + f"?id={separate}", dict(form, semesterId=next_term, unitId=office_b,
                                             teacherIds=[outsider], revision=1))
    assert [item["revision"] for item in peer.call(PATH + f"/history?id={separate}")["list"]] == [2]
    assert [item["revision"] for item in reviewer.call(PATH + f"/history?id={separate}")["list"]] == [2, 1]

    export_content = export(planner, term)
    other_code = reviewer.call(PATH + f"?semesterId={term}&officeId={office_b}")["list"][0]["code"]
    assert record["code"] in export_content and other_code not in export_content and "计划总课时" in export_content
    admin.call("/system/permission/assign-role-data-scope", {"roleId": planner_role, "dataScope": 5, "dataScopeDeptIds": []})
    assert planner.call(PATH + f"?semesterId={term}")["total"] == 2
    planner.call(PATH, dict(form, standardCourseId=browser_course), expect=403)

    package = admin.call("/system/tenant-package/create", {"name": "计划隔离 " + N, "status": 0,
        "menuIds": [menus["edu:teaching-task:query"]]})
    foreign_name, foreign_pass = "planforeign" + N, token_urlsafe(10)
    tenant = admin.call("/system/tenant/create", {"name": "计划测试租户 " + N, "contactName": "隔离验收", "status": 0,
        "packageId": package, "accountCount": 5, "username": foreign_name, "password": foreign_pass,
        "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    foreign = Client(tenant).login(foreign_name, foreign_pass)
    assert foreign.call(PATH + f"?semesterId={term}")["total"] == 0
    foreign.call(PATH + f"/history?id={identifier}", expect=MISSING)

    other_dept = h["department"](admin, "外学院 " + N)
    other_college = organization(admin, "COLLEGE", "外学院", deptId=other_dept)
    other_major = organization(admin, "MAJOR", "外学院专业", collegeId=other_college)
    other_class = organization(admin, "ADMIN_CLASS", "外学院行政班", majorId=other_major, gradeLevelId=grade)
    other_plan = admin.call(PATH, dict(form, unitId=other_college, adminClassId=other_class))
    assert reviewer.call(PATH + f"?semesterId={term}&collegeId={other_college}")["total"] == 0
    reviewer.call(PATH + f"/history?id={other_plan}", expect=MISSING)
    for actor in (foreign, personal, peer, planner, reviewer, admin):
        actor.call("/system/auth/logout", method="POST")

    (ROOT / "teaching-task-browser-fixture.json").write_text(json.dumps({
        "term": f"开课学期 T {N}", "course": browser_title, "courseId": browser_course,
        "office": f"网络教研室 {N}", "className": f"网络技术1班 {N}", "staff": staff_code
    }, ensure_ascii=False), encoding="utf-8")
    print("PASS teaching plans: drafts, team assignment, academic filters, concurrent revisions, approval and return, scoped Excel and tenant isolation")


if __name__ == "__main__":
    main()
