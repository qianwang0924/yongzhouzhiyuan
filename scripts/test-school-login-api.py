"""Validate local school configuration and native login with institutional identifiers."""
import json
import runpy
from pathlib import Path
from urllib.request import urlopen

h = runpy.run_path(str(Path(__file__).with_name("test-chapters-api.py")))
ROOT, Client, N, PASSWORD = (h[key] for key in ("ROOT", "Client", "N", "PASSWORD"))


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    fixture = json.loads((ROOT / "chapters-browser-fixture.json").read_text(encoding="utf-8"))
    with urlopen("http://127.0.0.1:48080/admin-api/edu/brand/school-login", timeout=10) as result:
        assert json.load(result)["data"] == 1
    for alias, username, password, workspace in [
        (fixture["teacherNumber"], fixture["teacher"], fixture["teacherPassword"], "teaching"),
        (fixture["studentNumber"], fixture["student"], fixture["studentPassword"], "learning")
    ]:
        client = Client().login(alias, password)
        assert client.call("/system/auth/get-permission-info")["user"]["username"] == username
        assert client.call("/edu/workspaces/" + workspace)
        client.call("/system/auth/logout", method="POST")
    admin = Client().login("admin", PASSWORD)
    for code in ("edu_school_operations", "edu_school_dean", "edu_school_office_head", "edu_school_instructor", "edu_school_learner"):
        assert admin.call(f"/system/role/page?code={code}")["list"][0]["code"] == code
    applicant = Client()
    for _ in range(4):
        applicant.call("/system/auth/login", {"username": "risk" + N, "password": "FixtureOnly"},
                       expect=1_002_000_000)
    applicant.call("/system/auth/login", {"username": "risk" + N, "password": "FixtureOnly"},
                   expect=1_002_000_011)
    admin.call("/system/auth/logout", method="POST")
    print("PASS configured tenant, native username and number lookup, role templates and captcha-on-risk response")


if __name__ == "__main__":
    main()
