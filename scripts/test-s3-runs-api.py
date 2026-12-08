"""End-to-end verification of separate teaching classes and self-enrolment in edu_verify."""
import json
import re
import runpy
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe

h = runpy.run_path(str(Path(__file__).with_name("test-courses-api.py")))
Client, ROOT, N, PASSWORD = (h[k] for k in ("Client", "ROOT", "NONCE", "SEED_PASSWORD"))
make_account, department, create_org, assign_menu = (h[k] for k in ("make_account", "department", "create_org", "assign_menu"))
COURSES = "/edu/courses"
RUNS = "/edu/runs"
INV = "/edu/invitations"
OPERATIONS = "/edu/management/operations"
NOT_FOUND, INVALID, RESTRICTED, FULL, NO_CODE = 1_090_001_000, 1_090_001_003, 1_090_006_000, 1_090_006_001, 1_090_007_000


def role(admin, all_ids, suffix, permissions):
    rid = admin.call("/system/role/create", {"name": "S3验收 " + suffix + " " + N,
        "code": suffix + N, "sort": 98, "status": 0})
    assign_menu(admin, {"id": rid, "menuIds": list({all_ids[key] for key in permissions})})
    return rid


def term(admin, suffix, starts, ends):
    year = admin.call("/edu/calendar/years/create", {
        "code": "YR" + suffix + N, "name": "开课学年 " + suffix + " " + N, "startsAt": starts, "endsAt": ends})
    semester = admin.call("/edu/calendar/semesters/create", {
        "academicYearId": year, "code": "TR" + suffix + N,
        "name": "开课学期 " + suffix + " " + N, "startsAt": starts, "endsAt": ends})
    admin.call(f"/edu/calendar/semesters/enabled?id={semester}&enabled=true", method="PUT")
    return semester


def issue(actor, class_id, limit, approval=False):
    result = actor.call(INV + f"?classId={class_id}", {"hours": 4, "useLimit": limit, "approvalRequired": approval})
    assert len(result["code"]) == 22 and "codeDigest" not in result
    return result


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    menu_rows = admin.call("/system/menu/list")
    menu_ids = {row["permission"]: row["id"] for row in menu_rows if row.get("permission")}
    menu_ids["courses"] = next(row["id"] for row in menu_rows if row.get("path") == "/courses" and row["parentId"] == 0)
    management = ("courses", "edu:workspace:teaching", "edu:course:list", "edu:course:query", "edu:course:add",
                  "edu:course:edit", "edu:course:archive", "edu:course:team", "edu:offering:list",
                  "edu:offering:edit", "edu:offering:state", "edu:class:list", "edu:class:edit",
                  "edu:class:members", "edu:class:roster", "edu:class:export", "edu:invite:list",
                  "edu:invite:edit", "edu:invite:approve", "edu:class:transfer", "edu:class:merge", "edu:operations:query")
    aid = role(admin, menu_ids, "runowner", management)
    bid = role(admin, menu_ids, "runhelper", ("courses", "edu:workspace:teaching", "edu:course:list", "edu:course:query",
               "edu:offering:list", "edu:class:list", "edu:class:members", "edu:class:roster", "edu:invite:list", "edu:class:transfer"))
    learner_role = role(admin, menu_ids, "runlearn", ("edu:workspace:learning", "edu:invite:join"))
    da, db = (department(admin, f"开课部门 {key} {N}") for key in ("A", "B"))
    ca = create_org(admin, "COLLEGE", "RunCollege", deptId=da)
    cb = create_org(admin, "COLLEGE", "RunOtherCollege", deptId=db)
    major_a = create_org(admin, "MAJOR", "RunMajor", collegeId=ca)
    used = {row["entryYear"] for row in admin.call("/edu/org/GRADE/page?pageSize=200")["list"]}
    grade = create_org(admin, "GRADE", "RunGrade", entryYear=next(y for y in range(8999, 8600, -1) if y not in used))
    ac1 = create_org(admin, "ADMIN_CLASS", "RunAdminA", majorId=major_a, gradeLevelId=grade)
    ac2 = create_org(admin, "ADMIN_CLASS", "RunAdminB", majorId=major_a, gradeLevelId=grade)
    admin.call("/edu/scopes/org/grant", {"roleId": aid, "permission": "edu:course:add", "collegeId": ca})
    uname, passwd, teacher_id = make_account(admin, "runowner", da, (aid,))
    aname, apass, assistant_id = make_account(admin, "runassistant", da, (bid,))
    teacher, assistant = Client().login(uname, passwd), Client().login(aname, apass)
    learners = []
    for i in range(6):
        name, secret, uid = make_account(admin, "lrun" + str(i), da, (learner_role,))
        sid = admin.call("/edu/profiles/STUDENT/create",
                         {"collegeId": ca, "unitId": ac1 if i == 0 else ac2, "userId": uid, "code": f"R{i}-{N}"})
        learners.append((name, secret, uid, sid, Client().login(name, secret)))
    clients = [item[-1] for item in learners]
    assert teacher.call("/edu/management/overview")["classCount"] == 0
    y1 = term(admin, "A", "2026-09-01", "2027-01-31")
    y2 = term(admin, "B", "2027-02-01", "2027-07-31")
    course_name = "路由与交换技术 " + N
    course = teacher.call(COURSES, {"collegeId": ca, "majorId": major_a, "name": course_name})
    assert re.fullmatch(r"CRS-[0-9A-F]{20}", teacher.call(COURSES + f"/get?id={course}")["code"])
    teacher.call(COURSES + f"/team?id={course}", {"userId": assistant_id, "identity": "ASSISTANT"}, method="PUT")
    run_a = {"semesterId": y1, "code": "autumn-" + N, "name": "秋季开课 " + N, "startsAt": "2026-09-01", "endsAt": "2027-01-31"}
    run_b = {"semesterId": y2, "name": "春季开课 " + N, "startsAt": "2027-02-01", "endsAt": "2027-07-31"}
    teacher.call(RUNS + f"/offerings?courseId={course}", dict(run_a, startsAt="2025-01-02"), expect=1_090_001_001)
    a = teacher.call(RUNS + f"/offerings?courseId={course}", run_a)
    b = teacher.call(RUNS + f"/offerings?courseId={course}", run_b)
    teacher.call(RUNS + f"/offerings/state?id={a}&status=0", method="PUT", expect=INVALID)
    assert {x["semesterId"] for x in teacher.call(RUNS + f"/offerings?courseId={course}")} == {y1, y2}
    assert re.fullmatch(r"RUN-[0-9A-F]{20}", next(row["code"] for row in teacher.call(RUNS + f"/offerings?courseId={course}") if row["id"] == b))
    admin.call(f"/edu/calendar/semesters/archive?id={y1}", method="PUT", expect=RESTRICTED)
    teacher.call(COURSES + f"/state?id={course}&status=2", method="PUT", expect=RESTRICTED)

    def klass(offering, name, capacity, assigned=False):
        return teacher.call(RUNS + f"/classes?offeringId={offering}",
               {"name": name + " " + N, "code": name + "-" + N, "capacity": capacity,
                **({"assistantId": assistant_id} if assigned else {})})
    first, second, third = klass(a, "TC1", 1, True), klass(a, "TC2", 3), klass(a, "TC3", 2)
    new_term_class = klass(b, "TCNEW", 4)
    teacher.call(RUNS + f"/offerings/state?id={a}&status=0", method="PUT")
    teacher.call(RUNS + f"/offerings/state?id={b}&status=0", method="PUT")
    assert len(teacher.call(RUNS + f"/classes?offeringId={a}")) == 3
    assert [row["id"] for row in assistant.call(RUNS + f"/classes?offeringId={a}")] == [first]
    assert teacher.call(RUNS + "/classes/mine")["total"] == 4
    assert teacher.call(RUNS + f"/classes/mine?semesterId={y2}")["list"][0]["id"] == new_term_class
    assert {y1, y2} <= {row["id"] for row in teacher.call(RUNS + "/classes/mine/semesters")}
    assert [row["id"] for row in teacher.call(RUNS + f"/offerings/mine?semesterId={y2}")["list"]] == [b]
    assert [row["id"] for row in teacher.call(RUNS + f"/offerings/mine?semesterId={y1}")["list"]] == [a]
    assert [row["id"] for row in assistant.call(RUNS + "/classes/mine")["list"]] == [first]

    def roster(actor, class_id, expect=0):
        return actor.call(RUNS + f"/members?classId={class_id}", expect=expect)
    assert teacher.call(RUNS + f"/members?classId={new_term_class}")["total"] == 0
    assert teacher.call(RUNS + f"/members?classId={second}", {"adminClassId": ac1, "studentIds": []}) == 0
    assert teacher.call(RUNS + f"/members?classId={first}", {"adminClassId": ac1}) == 1
    assert teacher.call(RUNS + f"/members?classId={first}", {"adminClassId": ac1}) == 0
    teacher.call(RUNS + f"/members?classId={first}", {"adminClassId": ac2, "studentIds": [learners[1][3]]}, expect=FULL)
    teacher.call(RUNS + f"/members?classId={first}", {"adminClassId": ac1, "studentIds": [learners[1][3]]}, expect=1_090_003_000)
    assert roster(assistant, first)["list"][0]["studentId"] == learners[0][3]
    roster(assistant, second, expect=NOT_FOUND)
    admin.call(f"/edu/profiles/STUDENT/transfer?id={learners[0][3]}",
               {"collegeId": ca, "unitId": ac2, "reason": "核对教学班行政班快照"}, method="PUT")
    assert "RunAdminA" in roster(teacher, first)["list"][0]["adminClassName"]
    assert roster(teacher, second)["total"] == 0
    assert teacher.call("/edu/management/overview")["classCount"] == 4
    assert teacher.call(RUNS + f"/adjustments/targets?classId={first}") == {str(second): f"TC2 {N}", str(third): f"TC3 {N}"}
    assert assistant.call(RUNS + f"/adjustments/targets?classId={first}") == {}
    first_member = roster(teacher, first)["list"][0]["id"]
    adjust = lambda actor, src, body, expect=0, merge=False: actor.call(
        RUNS + f"/adjustments/{'merge' if merge else 'transfer'}?classId={src}", body, expect=expect)
    move = {"targetClassId": second, "reason": "核对目标班权限", "memberIds": [first_member]}
    adjust(assistant, first, move, expect=NOT_FOUND)
    adjust(assistant, first, {"targetClassId": second, "reason": "拒绝无功能权合班"}, expect=403, merge=True)
    adjust(teacher, first, dict(move, targetClassId=new_term_class), expect=NOT_FOUND)
    print("PASS cross-semester instances, shared course metadata, three separated rosters, duplicate/capacity rules, and class-specific grants")

    invitation = issue(teacher, second, 1)
    assert clients[1].call(INV + "/preview", {"code": invitation["code"]})["classId"] == second
    with ThreadPoolExecutor(max_workers=2) as pool:
        responses = list(pool.map(lambda c: c.call(INV + "/join", {"code": invitation["code"]}, expect=(0, NO_CODE)), clients[1:3]))
    assert responses.count("JOINED") == 1
    winner_index = responses.index("JOINED") + 1
    loser_index = 3 - winner_index
    assert clients[winner_index].call(INV + "/join", {"code": invitation["code"]}) == "JOINED"
    assert clients[winner_index].call(INV + "/learning?history=false")["total"] == 1
    clients[loser_index].call(INV + f"/learning/detail?classId={second}", expect=NOT_FOUND)
    assert roster(teacher, second)["total"] == 1
    assert roster(teacher, new_term_class)["total"] == 0
    listed = teacher.call(INV + f"/page?classId={second}")["list"][0]
    assert listed["usedCount"] == 1 and listed.get("code") is None and "codeDigest" not in listed
    assistant.call(INV + f"/page?classId={second}", expect=NOT_FOUND)
    teacher.call(COURSES + f"/team?id={course}&userId={assistant_id}", method="DELETE")
    roster(assistant, first, expect=NOT_FOUND)
    assert assistant.call(RUNS + "/classes/mine")["total"] == 0

    pending = issue(teacher, third, 2, approval=True)
    assert clients[3].call(INV + "/join", {"code": pending["code"]}) == "PENDING"
    assert clients[3].call(INV + "/join", {"code": pending["code"]}) == "PENDING"
    assert clients[3].call(INV + "/learning")["total"] == 0
    request = teacher.call(INV + f"/queue?classId={third}")["list"][0]
    teacher.call(INV + f"/decide?classId={third}&id={request['id']}&approve=true", method="PUT")
    assert clients[3].call(INV + "/mine")["list"][0]["status"] == 1
    assert clients[3].call(INV + f"/learning/detail?classId={third}")["courseName"] == course_name
    assert clients[3].call(INV + f"/learning?semesterId={y1}")["total"] == 1
    assert clients[3].call(INV + f"/learning?semesterId={y2}")["total"] == 0

    s = teacher.call(RUNS + f"/classes?offeringId={a}", {"name": "转出教学班 " + N, "capacity": 5})
    t = teacher.call(RUNS + f"/classes?offeringId={a}", {"name": "转入教学班 " + N, "capacity": 1})
    target = next(row for row in teacher.call(RUNS + f"/classes?offeringId={a}") if row["id"] == t)
    assert re.fullmatch(r"CLS-[0-9A-F]{20}", target["code"])
    teacher.call(RUNS + f"/classes?offeringId={a}&id={t}", {"name": target["name"], "capacity": 1})
    assert next(row for row in teacher.call(RUNS + f"/classes?offeringId={a}") if row["id"] == t)["code"] == target["code"]
    picked = [learners[4][3], learners[5][3]]
    teacher.call(RUNS + f"/members?classId={s}", {"adminClassId": ac2, "studentIds": picked})
    teacher.call(RUNS + f"/members?classId={t}", {"adminClassId": ac2, "studentIds": picked[:1]})
    src_ids = [row["id"] for row in roster(teacher, s)["list"]]
    form = {"targetClassId": t, "reason": "整批容量及历史验证", "memberIds": src_ids}
    adjust(teacher, s, form, expect=FULL)
    assert teacher.call(RUNS + f"/adjustments/history?classId={s}") == []
    assert all(row["status"] == 0 for row in roster(teacher, s)["list"])
    teacher.call(RUNS + f"/classes?offeringId={a}&id={t}", {"name": target["name"], "capacity": 3})
    moved = adjust(teacher, s, dict(form, memberIds=src_ids + src_ids[:1]))
    assert (moved["movedCount"], moved["duplicateCount"], moved["operation"]) == (2, 1, "TRANSFER")
    assert all(row["status"] == 1 for row in roster(teacher, s)["list"])
    assert {row["action"] for row in teacher.call(RUNS + f"/members/history?classId={t}")} == {"JOIN", "MOVE_IN"}
    assert sum(row.get("adjustmentId") == moved["id"] for row in teacher.call(RUNS + f"/members/history?classId={s}")) == 2
    assert roster(teacher, t)["total"] == 2
    adjust(teacher, s, form, expect=NOT_FOUND)
    combined = adjust(teacher, t, {"targetClassId": s, "reason": "核对合班后源班保留"}, merge=True)
    assert (combined["movedCount"], combined["duplicateCount"]) == (2, 0)
    assert next(row for row in teacher.call(RUNS + f"/classes?offeringId={a}") if row["id"] == t)["status"] == 2
    assert teacher.call(RUNS + f"/adjustments/history?classId={t}")[0]["id"] == combined["id"]
    assert roster(teacher, t)["total"] == 2 and all(row["status"] == 1 for row in roster(teacher, t)["list"])
    assert roster(teacher, s)["total"] == 2 and all(row["status"] == 0 for row in roster(teacher, s)["list"])
    print("PASS target scopes, capacity rollback, generated class identifiers, bulk deduplication, merge archive and retained member history")

    operations_path = OPERATIONS + f"?collegeId={ca}&majorId={major_a}&semesterId={y1}"
    assert teacher.call(operations_path)["groups"] == []
    admin.call("/edu/scopes/org/grant", {"roleId": aid, "permission": "edu:operations:query", "collegeId": ca})
    report = teacher.call(operations_path)
    assert report["totals"] == {"courses": 1, "offerings": 1, "classes": 5, "teachers": 1, "enrollments": 5, "students": 5}, report
    assert len(report["groups"]) == 1 and report["groups"][0]["semesterId"] == y1
    assert report["teachers"][0]["userId"] == teacher_id and report["teachers"][0]["classes"] == 5
    assert {row["bucket"]: row["classes"] for row in report["sizes"]} == {0: 1, 1: 4}
    assert teacher.call(OPERATIONS + f"?collegeId={cb}")["totals"]["courses"] == 0
    assistant.call(operations_path, expect=403)
    overview = teacher.call("/edu/management/overview")["operations"]
    semester = overview.get("semesterId")
    expected = teacher.call(OPERATIONS + (f"?semesterId={semester}" if semester else ""))["totals"]
    assert overview["totals"] == expected
    print("PASS scoped real counts, class distributions, teacher totals and management overview")

    teacher.call(RUNS + f"/offerings/state?id={a}&status=2", method="PUT")
    teacher.call(RUNS + f"/offerings/state?id={a}&status=3", method="PUT")
    assert clients[3].call(INV + "/learning?history=true")["total"] == 1
    assert clients[3].call(INV + "/learning?history=false")["total"] == 0
    teacher.call(RUNS + f"/members?classId={third}", {"adminClassId": ac2}, expect=INVALID)
    assert teacher.call(RUNS + f"/members/history?classId={third}")[0]["action"] == "JOIN"
    admin.call(f"/edu/calendar/semesters/archive?id={y1}", method="PUT")
    print("PASS invitation contention, one-time code disclosure, approval, member history, learner isolation and closed-run write protection")

    native_ids = {row["id"] for row in menu_rows if (row.get("permission") or "").startswith(
        ("system:role:", "system:user:", "system:permission:", "system:dept:"))}
    edu_ids = {menu_ids[item] for item in management}
    edu_ids.update(menu_ids[key] for key in ("edu:workspace:learning", "edu:invite:join"))
    package = admin.call("/system/tenant-package/create", {
        "name": "课程隔离 " + N, "status": 0, "menuIds": list(native_ids | edu_ids)})
    foreign_user, foreign_pw = "runforeign" + N, token_urlsafe(10)
    tenant = admin.call("/system/tenant/create", {"name": "课程租户 " + N, "contactName": "隔离验收",
        "status": 0, "packageId": package, "accountCount": 12, "username": foreign_user,
        "password": foreign_pw, "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    admin.call(COURSES + f"/get?id={course}", visit=tenant, expect=(401, 403))
    tenant_admin = Client(tenant).login(foreign_user, foreign_pw)
    assert tenant_admin.call(operations_path)["totals"]["courses"] == 0
    adjust(tenant_admin, first, move, expect=NOT_FOUND)
    local_role = role(tenant_admin, menu_ids, "runforeign", ("courses", "edu:course:list", "edu:course:query",
                       "edu:offering:list", "edu:class:list", "edu:class:members"))
    other_name, other_pw, _ = make_account(tenant_admin, "runother", None, (local_role,))
    other = Client(tenant).login(other_name, other_pw)
    assert other.call(COURSES + "/page")["total"] == 0
    other.call(COURSES + f"/get?id={course}", expect=NOT_FOUND)
    other.call(RUNS + f"/offerings?courseId={course}", expect=NOT_FOUND)
    other.call(RUNS + f"/members?classId={first}", expect=NOT_FOUND)
    print("PASS a real second tenant could not read another tenant's course, offering, or roster")

    assert teacher.call("/edu/workspaces/teaching") is True
    clients[4].call("/edu/workspaces/teaching", expect=403)
    assert clients[4].call("/edu/workspaces/learning") is True
    assign_menu(admin, {"id": aid, "menuIds": [menu_ids[key] for key in management if key != "edu:workspace:teaching"]})
    teacher.call("/edu/workspaces/teaching", expect=403)
    assert teacher.call(COURSES + "/page")["total"] >= 1
    assign_menu(admin, {"id": aid, "menuIds": [menu_ids[key] for key in management if key != "edu:operations:query"]})
    print("PASS workspace admission follows live permissions independently of course functions")

    browser_invite = issue(teacher, new_term_class, 3)
    browser_target = "浏览器转入班 " + N
    teacher.call(RUNS + f"/classes?offeringId={b}", {"name": browser_target, "capacity": 20})
    (ROOT / "runs-browser-fixture.json").write_text(json.dumps({
        "teacher": uname, "teacherPassword": passwd, "student": learners[4][0], "studentPassword": learners[4][1],
        "courseId": course, "course": course_name, "class": f"TCNEW {N}", "offering": run_b["name"],
        "invite": browser_invite["code"], "adjustmentTarget": browser_target, "collegeId": ca,
        "semesterName": "开课学期 A " + N, "springSemester": "开课学期 B " + N
    }, ensure_ascii=False), encoding="utf-8")
    for actor in [teacher, assistant, *clients, other, tenant_admin, admin]:
        actor.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
