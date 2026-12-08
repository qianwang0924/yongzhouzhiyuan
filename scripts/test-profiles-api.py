"""Exercise real accounts, organization rows, policies and profile history in edu_verify."""
import json
import runpy
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe

organization = runpy.run_path(str(Path(__file__).with_name("test-organization-api.py")))
Client = organization["Client"]
ROOT = organization["ROOT"]
NONCE = organization["NONCE"]
SEED_PASSWORD = organization["SEED_PASSWORD"]
create_org = organization["create"]
department = organization["dept"]
org_status = organization["status"]
assign_menu = organization["assign_menu"]
BASE = "/edu/profiles"
ACTIONS = ("list", "query", "add", "edit", "transfer", "state")
SCOPE = "/edu/scopes/org"
MISSING = 1_090_001_000
WRONG_STATE = 1_090_001_003
WRONG_ACCOUNT = 1_090_003_001
DUPLICATE = 1_090_003_002
DEPENDENCY = 1_090_003_003


def make_account(admin, prefix, dept, roles=()):
    username = prefix + NONCE
    password = token_urlsafe(11)
    uid = admin.call("/system/user/create", {"username": username, "nickname": "档案验收 " + prefix,
                     "password": password, "deptId": dept, "postIds": []})
    if roles:
        admin.call("/system/permission/assign-user-role", {"userId": uid, "roleIds": list(roles)})
    return username, password, uid


def role(admin, menus, suffix, actions):
    data = {"name": "档案验收 " + suffix + " " + NONCE, "code": suffix + NONCE, "sort": 99, "status": 0}
    rid = admin.call("/system/role/create", data)
    assign_menu(admin, {"id": rid, "menuIds": [menus["root"], menus["edu:profile:list"],
               *[menus["edu:profile:" + a] for a in actions if a != "list"]]})
    return rid


def grant(admin, role_id, action, college_id):
    return admin.call(SCOPE + "/grant", {"roleId": role_id, "permission": "edu:profile:" + action,
                                        "collegeId": college_id})


def endpoint(kind, action, ref=None):
    return f"{BASE}/{kind}/{action}" + (f"?id={ref}" if ref is not None else "")


def add(admin, kind, user, college, unit, label, expect=0, **fields):
    return admin.call(endpoint(kind, "create"), {"userId": user, "collegeId": college, "unitId": unit,
                      "code": label + NONCE, **fields}, expect=expect)


def move(client, kind, ref, college, unit, expect=0, reason="实际调动验收"):
    return client.call(endpoint(kind, "transfer", ref), {"collegeId": college, "unitId": unit, "reason": reason},
                       method="PUT", expect=expect)


def state(client, kind, ref, action, expect=0):
    return client.call(endpoint(kind, "state", ref), {"action": action, "reason": "业务状态验收"},
                       method="PUT", expect=expect)


def main():
    assert (ROOT / "backend.mode").read_text() == "verify", "Fixture creation requires edu_verify"
    admin = Client().login("admin", SEED_PASSWORD)
    Client().call(endpoint("TEACHER", "page"), expect=401)
    all_menus = admin.call("/system/menu/list")
    menus = {m["permission"]: m["id"] for m in all_menus if m.get("permission")}
    menus["root"] = next(m["id"] for m in all_menus if m.get("path") == "/education")

    da, db = [department(admin, "档案部门 " + key + " " + NONCE) for key in ("A", "B")]
    doa = department(admin, "档案教研室 " + NONCE, da)
    a = create_org(admin, "COLLEGE", "ProfileA", deptId=da)
    b = create_org(admin, "COLLEGE", "ProfileB", deptId=db)
    office = create_org(admin, "OFFICE", "ProfileOffice", collegeId=a, deptId=doa)
    majors = [create_org(admin, "MAJOR", f"ProfileMajor{key}", collegeId=cid) for key, cid in (("A", a), ("B", b))]
    used = {row["entryYear"] for row in admin.call("/edu/org/GRADE/page?pageSize=200")["list"]}
    entry = next(year for year in range(9999, 9600, -1) if year not in used)
    grade = create_org(admin, "GRADE", "ProfileGrade", entryYear=entry)
    ca = create_org(admin, "ADMIN_CLASS", "ProfileClassA", majorId=majors[0], gradeLevelId=grade)
    ca2 = create_org(admin, "ADMIN_CLASS", "ProfileClassA2", majorId=majors[0], gradeLevelId=grade)
    cb = create_org(admin, "ADMIN_CLASS", "ProfileClassB", majorId=majors[1], gradeLevelId=grade)
    _, _, shared = make_account(admin, "prshared", doa)
    outside_name, _, outside = make_account(admin, "proutside", db)
    browser_name, _, _ = make_account(admin, "prbrowser", doa)
    new_name, _, spare = make_account(admin, "prspare", doa)
    admin.call(BASE + "/account-options?collegeId=" + str(a) + "&username=" + new_name)
    teacher = add(admin, "TEACHER", shared, a, office, "t-", title="讲师")
    student = add(admin, "STUDENT", shared, a, ca, "s-")
    student_b = add(admin, "STUDENT", outside, b, cb, "sb-")
    add(admin, "STUDENT", spare, a, cb, "forged-", expect=1_090_002_001)
    add(admin, "TEACHER", shared, a, None, "duplicate-", expect=DUPLICATE)
    add(admin, "STUDENT", spare, a, ca, "s-", expect=DUPLICATE)
    add(admin, "TEACHER", 9223372036854775807, a, None, "missing-", expect=WRONG_ACCOUNT)
    assert admin.call(endpoint("TEACHER", "get", teacher))["userId"] == shared
    assert admin.call(endpoint("STUDENT", "get", student))["userId"] == shared
    assert admin.call(endpoint("TEACHER", "page") + "?code=t-" + NONCE)["total"] == 1
    org_status(admin, "OFFICE", office, False, DEPENDENCY)
    org_status(admin, "ADMIN_CLASS", ca, False, DEPENDENCY)
    admin.call(endpoint("TEACHER", "update", teacher), {"code": "t-" + NONCE, "title": ""},
               method="PUT")
    assert not admin.call(endpoint("TEACHER", "get", teacher)).get("title")
    move(admin, "TEACHER", teacher, a, None)
    assert not admin.call(endpoint("TEACHER", "get", teacher)).get("unitId")
    org_status(admin, "OFFICE", office, False)
    move(admin, "TEACHER", teacher, a, office, expect=1_090_002_001)
    org_status(admin, "OFFICE", office, True)
    move(admin, "TEACHER", teacher, a, office)
    state(admin, "TEACHER", teacher, "DISABLE")
    org_status(admin, "OFFICE", office, False)
    state(admin, "TEACHER", teacher, "ENABLE", expect=1_090_002_001)
    org_status(admin, "OFFICE", office, True)
    state(admin, "TEACHER", teacher, "ENABLE")
    assert [item["event"] for item in admin.call(endpoint("TEACHER", "history", teacher))["list"]] == [
        "ENABLE", "DISABLE", "TRANSFER", "TRANSFER", "CREATE"]
    print("PASS independent profiles on one real account, uniqueness, validated parents, teacher state and organization reference protection")

    ra = role(admin, menus, "prwriter", ("list", "query", "add", "edit", "transfer"))
    rb = role(admin, menus, "prreader", ("list", "query"))
    for act in ("list", "query", "add", "edit", "transfer"):
        grant(admin, ra, act, a)
    for act in ("list", "query"):
        grant(admin, rb, act, b)
    name, password, _ = make_account(admin, "prwriter", da, (ra, rb))
    editor = Client().login(name, password)
    assert editor.call(endpoint("STUDENT", "page") + f"?collegeId={a}")["total"] == 1
    assert editor.call(endpoint("STUDENT", "page") + f"?collegeId={b}")["total"] == 1
    editor.call(endpoint("STUDENT", "update", student_b), {"code": "bad-" + NONCE}, method="PUT", expect=MISSING)
    move(editor, "STUDENT", student, b, cb, expect=403)
    move(editor, "STUDENT", student_b, a, ca, expect=MISSING)
    editor.call(BASE + f"/STUDENT/unit-options?collegeId={b}&permission=edu:profile:transfer", expect=403)
    assert not editor.call(BASE + f"/account-options?collegeId={a}&username={outside_name}")
    assert any(row["id"] == spare for row in editor.call(BASE + f"/account-options?collegeId={a}&username={new_name}"))
    add(editor, "TEACHER", outside, a, office, "unauthorized-", expect=WRONG_ACCOUNT)
    add(editor, "TEACHER", spare, a, office, "permitted-")
    move(editor, "STUDENT", student, a, ca2)
    hist = editor.call(endpoint("STUDENT", "history", student))["list"]
    assert hist[0]["event"] == "TRANSFER" and "ProfileClassA2" in hist[0]["orgAfter"] and hist[0]["creator"]
    allowed_move = grant(admin, ra, "transfer", b)
    move(editor, "STUDENT", student, b, cb)
    admin.call(SCOPE + f"/revoke?id={allowed_move}", method="PUT")
    move(editor, "STUDENT", student, a, ca, expect=MISSING)
    # A restricted reader with access to the destination cannot read the former college's history.
    b_name, b_secret, _ = make_account(admin, "prreader", db, (rb,))
    b_reader = Client().login(b_name, b_secret)
    assert b_reader.call(endpoint("STUDENT", "history", student))["total"] == 0
    assert admin.call(endpoint("STUDENT", "history", student))["total"] == 3
    with ThreadPoolExecutor(max_workers=2) as pool:
        futures = [pool.submit(state, admin, "STUDENT", student, "ARCHIVE", (0, WRONG_STATE)) for _ in range(2)]
        for future in futures:
            future.result()
    assert admin.call(endpoint("STUDENT", "get", student))["status"] == 2
    assert [h["event"] for h in admin.call(endpoint("STUDENT", "history", student))["list"]].count("ARCHIVE") == 1
    move(admin, "STUDENT", student, a, ca, expect=WRONG_STATE)
    print("PASS college filter, native account picker, transfer permissions on both sides, masked history, immediate revocation and single archive event")

    native = {m["id"] for m in all_menus if (m.get("permission") or "").startswith(
        ("system:role:", "system:user:", "system:permission:"))}
    profile_menus = {menus["edu:profile:" + action] for action in ACTIONS}
    scope_menus = {menus["edu:scope:" + action] for action in ("list", "grant", "revoke")}
    package = admin.call("/system/tenant-package/create", {"name": "档案隔离 " + NONCE, "status": 0,
                         "menuIds": list(native | profile_menus | scope_menus | {menus["root"]})})
    second_name, second_password = "ptenant" + NONCE, token_urlsafe(11)
    tenant = admin.call("/system/tenant/create", {"name": "档案租户 " + NONCE, "contactName": "本地验收",
                        "status": 0, "packageId": package, "accountCount": 10, "username": second_name,
                        "password": second_password, "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    admin.call(endpoint("TEACHER", "page"), visit=tenant, expect=(401, 403))
    second_admin = Client(tenant).login(second_name, second_password)
    second_role = role(second_admin, menus, "prsecond", ("list", "query"))
    grant(second_admin, second_role, "list", 0)
    grant(second_admin, second_role, "query", 0)
    foreign_name, foreign_secret, _ = make_account(second_admin, "pforeign", None, (second_role,))
    foreign = Client(tenant).login(foreign_name, foreign_secret)
    assert foreign.call(endpoint("TEACHER", "page"))["total"] == 0
    foreign.call(endpoint("TEACHER", "get", teacher), expect=MISSING)
    foreign.call(endpoint("STUDENT", "history", student), expect=MISSING)
    print("PASS tenant data boundary on list, detail and history")

    (ROOT / "profiles-browser-fixture.json").write_text(json.dumps({"collegeA": "ProfileA " + NONCE,
        "courseClass": "ProfileClassA " + NONCE, "targetClass": "ProfileClassA2 " + NONCE,
        "username": browser_name, "ordinary": name, "ordinaryPassword": password}, ensure_ascii=False),
        encoding="utf-8")
    for client in (foreign, second_admin, b_reader, editor, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
