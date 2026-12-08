"""Publish, schedule, pin and read actual course announcements in edu_verify."""
import json
import runpy
from pathlib import Path

h = runpy.run_path(str(Path(__file__).with_name("test-chapters-api.py")))
ROOT, Client = h["ROOT"], h["Client"]
root = "/edu/announcements"
NOT_FOUND = 1_090_001_000


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    fixture = json.loads((ROOT / "chapters-browser-fixture.json").read_text(encoding="utf-8"))
    teacher = Client().login(fixture["teacher"], fixture["teacherPassword"])
    learner = Client().login(fixture["student"], fixture["studentPassword"])
    other = Client().login(fixture["otherStudent"], fixture["otherPassword"])
    a, b, course = (fixture[key] for key in ("classId", "otherClassId", "courseId"))
    teacher_url = f"?courseId={course}"
    learner_url = f"/learn?classId={a}"
    title = "教学公告"
    draft = {"title": title, "body": "实验前完成预习", "pinned": True}
    item = teacher.call(root + teacher_url, draft)
    regular = teacher.call(root + teacher_url, dict(draft, title="普通公告", pinned=False))
    publish = root + "/publish" + teacher_url + f"&id={item}"
    assert teacher.call(root + teacher_url)["total"] >= 2
    assert learner.call(root + learner_url)["total"] == 0
    assert teacher.call(publish, {"classIds": [a]}) == 1
    teacher.call(root + "/publish" + teacher_url + f"&id={regular}", {"classIds": [a]})
    ordered = learner.call(root + learner_url)["list"]
    first = ordered[0]
    assert first["title"] == title and first["pinned"] is True and first["read"] is False
    assert first.get("body") is None
    target = root + f"/learn/read?classId={a}&id={first['id']}"
    other.call(target, method="PUT", expect=NOT_FOUND)
    assert other.call(root + f"/learn?classId={b}")["total"] == 0
    for _ in range(2):
        assert learner.call(target, method="PUT")["body"] == draft["body"]
    stat = root + "/stats" + teacher_url + f"&id={item}&classId={a}"
    assert teacher.call(stat)["readers"] == 1 and teacher.call(stat)["audience"] == 1
    assert learner.call(root + learner_url)["list"][0]["read"] is True

    teacher.call(root + teacher_url + f"&id={item}", dict(draft, body="新的实验安排"))
    assert teacher.call(publish, {"classIds": [a, b], "publishAt": "2090-09-01 15:30:00"}) == 2
    assert learner.call(root + learner_url)["list"][0]["id"] == first["id"]
    assert other.call(root + f"/learn?classId={b}")["total"] == 0
    assert teacher.call(publish, {"classIds": [b]}) == 3
    published = other.call(root + f"/learn?classId={b}")["list"][0]
    assert published["read"] is False and published["title"] == title
    assert other.call(root + f"/learn/read?classId={b}&id={published['id']}", method="PUT")["body"] == "新的实验安排"
    teacher.call(root + "/withdraw" + teacher_url + f"&id={item}", {"classIds": [a]}, method="PUT")
    assert not any(row["title"] == title for row in learner.call(root + learner_url)["list"])
    learner.call(target, method="PUT", expect=NOT_FOUND)
    assert other.call(root + f"/learn?classId={b}")["list"][0]["read"] is True
    for client in [teacher, learner, other]:
        client.call("/system/auth/logout", method="POST")
    print("PASS real posting, scheduled revisions, pins, edits, class isolation, deduplicated reads and class-specific withdrawal")


if __name__ == "__main__":
    main()
