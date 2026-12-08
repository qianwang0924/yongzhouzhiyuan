"""Course publishing, learning records and private attachments in edu_verify."""
import json
import runpy
from pathlib import Path


s = runpy.run_path(str(Path(__file__).with_name("test-s3-runs-api.py")))
f = runpy.run_path(str(Path(__file__).with_name("test-resources-api.py")))
Client, ROOT, N, PASSWORD = (s[key] for key in ("Client", "ROOT", "N", "PASSWORD"))
role, make_account, department, create_org, term, issue = (s[key] for key in
    ("role", "make_account", "department", "create_org", "term", "issue"))
RES, CH = "/edu/resources", "/edu/chapters"
MISSING, INPUT, STALE = 1_090_001_000, 1_090_009_000, 1_090_009_001


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    menus = admin.call("/system/menu/list")
    ids = {row["permission"]: row["id"] for row in menus if row.get("permission")}
    ids["courses"] = next(row["id"] for row in menus if row.get("path") == "/courses" and row["parentId"] == 0)
    teacher_permissions = ("courses", "edu:workspace:teaching", "edu:course:list", "edu:course:query", "edu:course:add",
        "edu:course:resources", "edu:course:resources-edit", "edu:offering:list", "edu:offering:edit", "edu:offering:state",
        "edu:class:list", "edu:class:edit", "edu:invite:edit", "edu:chapter:query", "edu:chapter:edit", "edu:chapter:publish",
        "edu:chapter:progress", "edu:announcement:query", "edu:announcement:edit", "edu:announcement:publish", "edu:announcement:stats")
    teacher_role = role(admin, ids, "chapterauthor", teacher_permissions)
    learner_role = role(admin, ids, "chapterlearner", ("edu:workspace:learning", "edu:invite:join", "edu:chapter:learn", "edu:announcement:read"))
    dept = department(admin, "章节教学学院 " + N)
    college = create_org(admin, "COLLEGE", "ChapterCollege", deptId=dept)
    major = create_org(admin, "MAJOR", "ChapterMajor", collegeId=college)
    used_years = {row["entryYear"] for row in admin.call("/edu/org/GRADE/page?pageSize=200")["list"]}
    grade = create_org(admin, "GRADE", "ChapterGrade", entryYear=next(y for y in range(8399, 8200, -1) if y not in used_years))
    placement = create_org(admin, "ADMIN_CLASS", "ChapterAdmin", majorId=major, gradeLevelId=grade)
    admin.call("/edu/scopes/org/grant", {"roleId": teacher_role, "permission": "edu:course:add", "collegeId": college})
    teacher_name, teacher_pw, teacher_id = make_account(admin, "chauthor", dept, (teacher_role,))
    teacher_number = "TCH-" + N
    admin.call("/edu/profiles/TEACHER/create", {"collegeId": college, "userId": teacher_id, "code": teacher_number})
    teacher = Client().login(teacher_name, teacher_pw)
    people = [make_account(admin, "chlearner" + str(i), dept, (learner_role,)) for i in range(2)]
    numbers = [f"STU-{index}-{N}" for index in range(len(people))]
    for (_, _, uid), number in zip(people, numbers):
        admin.call("/edu/profiles/STUDENT/create", {"collegeId": college, "unitId": placement, "userId": uid, "code": number})
    learner, other = [Client().login(name, password) for name, password, _ in people]
    course_name = "课程章节验收 " + N
    course = teacher.call("/edu/courses", {"collegeId": college, "name": course_name})
    academic = term(admin, "Chapter", "2026-09-01", "2027-01-30")
    offering = teacher.call(f"/edu/runs/offerings?courseId={course}", {"semesterId": academic,
        "name": "章节开课 " + N, "startsAt": "2026-09-01", "endsAt": "2027-01-30"})
    classes = ["网络技术 A班 " + N, "网络技术 B班 " + N]
    a, b = [teacher.call(f"/edu/runs/classes?offeringId={offering}", {"name": name, "capacity": 20}) for name in classes]
    teacher.call(f"/edu/runs/offerings/state?id={offering}&status=0", method="PUT")
    follow_up = term(admin, "ChapterFollow", "2027-02-01", "2027-07-30")
    second_offering = teacher.call(f"/edu/runs/offerings?courseId={course}", {"semesterId": follow_up,
        "name": "章节复用开课 " + N, "startsAt": "2027-02-01", "endsAt": "2027-07-30"})
    c = teacher.call(f"/edu/runs/classes?offeringId={second_offering}", {"name": "跨学期复用班 " + N, "capacity": 20})
    teacher.call(f"/edu/runs/offerings/state?id={second_offering}&status=0", method="PUT")
    one_term_only = teacher.call("/edu/courses", {"collegeId": college, "name": "单学期课程 " + N})
    teacher.call(f"/edu/runs/offerings?courseId={one_term_only}", {"semesterId": academic,
        "name": "单学期开课 " + N, "startsAt": "2026-09-01", "endsAt": "2027-01-30"})
    assert {row["courseId"] for row in teacher.call(f"/edu/runs/offerings/mine?semesterId={academic}")["list"]} == {course, one_term_only}
    following = teacher.call(f"/edu/runs/offerings/mine?semesterId={follow_up}")["list"]
    assert [row["courseId"] for row in following] == [course]
    assert following[0]["startsAt"] in ("2027-02-01", [2027, 2, 1])
    assert learner.call("/edu/invitations/join", {"code": issue(teacher, a, 1)["code"]}) == "JOINED"
    assert other.call("/edu/invitations/join", {"code": issue(teacher, b, 1)["code"]}) == "JOINED"
    assert other.call("/edu/invitations/join", {"code": issue(teacher, c, 1)["code"]}) == "JOINED"
    with f["raw"](teacher, f"{RES}/upload?courseId={course}", payload=(
        b'--chapters\r\nContent-Disposition: form-data; name="files"; filename="exercise.txt"\r\n'
        b'Content-Type: text/plain\r\n\r\nChapter exercise\r\n--chapters--\r\n'
    ), mime="multipart/form-data; boundary=chapters") as response:
        data = json.load(response)
        assert data["code"] == 0, data
        file = data["data"][0]
    q = f"?courseId={course}"
    introduction = [
        {"kind": "RICH_TEXT", "content": "<p><strong>学习目标</strong></p><marquee>unsupported formatting</marquee>"},
        {"kind": "CODE", "label": "输出练习", "content": "print('chapter')"},
        {"kind": "FILE", "resourceId": file["id"]}
    ]
    first = teacher.call(CH + q, {"title": "第一章 网络结构", "blocks": introduction})
    child = teacher.call(CH + q, {"title": "一、拓扑", "parentId": first, "blocks": [{"kind": "CODE", "content": "tree"}]})
    assert teacher.call(CH + "/detail" + q + f"&id={child}")["parentId"] == first
    teacher.call(CH + "/move" + q + f"&id={first}", {"targetId": child, "placement": "INSIDE"}, method="PUT", expect=INPUT)
    clone = teacher.call(CH + "/copy" + q + f"&id={child}", {}, method="POST")
    teacher.call(CH + "/move" + q + f"&id={clone}", {"targetId": first, "placement": "BEFORE"}, method="PUT")
    assert [row["id"] for row in teacher.call(CH + q) if row.get("parentId") is None] == [clone, first]
    teacher.call(CH + q + f"&id={clone}", method="DELETE")
    assert learner.call(CH + f"/learn?classId={a}") == []
    assert {item["id"] for item in teacher.call(CH + "/classes" + q)} == {a, b, c}
    ward = CH + f"/learn/detail?classId={a}&id={first}"
    publish = CH + "/publish" + q + f"&id={first}"
    assert teacher.call(publish, {"classIds": [a]}) == 1
    snapshot = learner.call(ward)
    assert snapshot["version"] == 1 and "<marquee" not in snapshot["blocks"][0]["content"]
    assert other.call(CH + f"/learn?classId={b}") == []
    other.call(ward, expect=MISSING)
    file_url = CH + f"/learn/file?classId={a}&id={first}&version=1&resourceId={file['id']}"
    with f["raw"](learner, file_url) as response:
        assert response.read() == b"Chapter exercise"
    other.call(file_url, expect=MISSING)
    learner.call(RES + f"/content?courseId={course}&id={file['id']}", expect=403)
    status = CH + f"/learn/record?classId={a}&id={first}&version=1&complete=true"
    assert learner.call(status, method="PUT") is True
    assert learner.call(ward)["completed"] is True
    other.call(status, method="PUT", expect=MISSING)
    assert len(teacher.call(CH + "/progress" + q + f"&classId={a}")["list"]) == 1
    assert teacher.call(CH + "/progress" + q + f"&classId={b}")["total"] == 0
    teacher.call(CH + q + f"&id={first}", {"title": "第一章 网络结构（新稿）", "blocks": introduction})
    assert learner.call(ward)["title"] == "第一章 网络结构"
    assert teacher.call(publish, {"classIds": [b], "opensAt": "2090-01-01 00:00:00"}) == 2
    assert other.call(CH + f"/learn?classId={b}") == []
    assert teacher.call(publish, {"classIds": [a, c]}) == 3
    learner.call(status, method="PUT", expect=STALE)
    assert not learner.call(ward)["completed"]
    teacher.call(RES + q, {"ids": [file["id"]]}, method="DELETE")
    with f["raw"](learner, file_url.replace("version=1", "version=3")) as response:
        assert response.read() == b"Chapter exercise"
    with f["raw"](other, file_url.replace(f"classId={a}&", f"classId={c}&").replace("version=1", "version=3")) as response:
        assert response.read() == b"Chapter exercise"
    assert not other.call(CH + f"/learn/detail?classId={c}&id={first}")["completed"]
    teacher.call(CH + "/withdraw" + q + f"&id={first}", {"classIds": [a]}, method="PUT")
    learner.call(ward, expect=MISSING)
    report = teacher.call(CH + "/progress" + q + f"&classId={a}")["list"]
    assert report[0]["version"] == 1 and report[0].get("completedAt")
    print("PASS chapter tree, timed audiences, safe rich text, cross-term resource reuse, immutable revisions, independent progress and withdrawal")

    (ROOT / "chapters-browser-fixture.json").write_text(json.dumps({
        "course": course_name, "teacher": teacher_name, "teacherPassword": teacher_pw,
        "student": people[0][0], "studentPassword": people[0][1], "className": classes[0],
        "semester": "开课学期 Chapter " + N, "teacherNumber": teacher_number, "studentNumber": numbers[0],
        "courseId": course, "classId": a, "otherClassId": b, "otherStudent": people[1][0], "otherPassword": people[1][1]
    }, ensure_ascii=False), encoding="utf-8")
    for client in (teacher, learner, other, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
