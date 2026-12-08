"""Exercise organization data and roles through the disposable verify profile."""
import json
import runpy
from datetime import datetime, timedelta
from pathlib import Path

helpers = runpy.run_path(str(Path(__file__).with_name("test-education-api.py")))
Client = helpers["Client"]
ROOT = helpers["ROOT"]
SEED_PASSWORD = helpers["SEED_PASSWORD"]
NONCE = helpers["NONCE"]
assign_menu = helpers["assign_menu"]
make_user = helpers["make_user"]
menu_tree_contains = helpers["menu_tree_contains"]
ORG = "/edu/org"
SCOPES = "/edu/scopes/org"
ACTIONS = ["list", "query", "add", "edit", "disable", "stats"]


def dept(client, name, parent=0):
    return client.call("/system/dept/create", {"name": name, "sort": 1, "status": 0, "parentId": parent})


def create(client, kind, name, **values):
    payload = {"name": f"{name} {NONCE}", **values}
    if kind != "GRADE":
        payload["code"] = f"{name}-{NONCE}"
    return client.call(f"{ORG}/{kind}/create", payload)


def status(client, kind, entity_id, enabled, expected=0):
    return client.call(f"{ORG}/{kind}/enabled?id={entity_id}&enabled={str(enabled).lower()}",
                       method="PUT", expect=expected)


def create_role(admin, menus, code, actions):
    role = {"name": f"组织验收 {code} {NONCE}", "code": "org" + code + NONCE, "sort": 99, "status": 0}
    role_id = admin.call("/system/role/create", role)
    ids = list({menus["root"], menus["edu:org:list"], *[menus["edu:org:" + action] for action in actions]})
    role.update(id=role_id, menuIds=ids)
    assign_menu(admin, role)
    return role


def grant(admin, role, action, college_id, expect=0):
    return admin.call(SCOPES + "/grant", {
        "roleId": role["id"], "permission": "edu:org:" + action, "collegeId": college_id
    }, expect=expect)


def main():
    assert (ROOT / "backend.mode").read_text() == "verify", "Fixture creation requires the verify profile"
    admin = Client().login("admin", SEED_PASSWORD)
    all_menus = admin.call("/system/menu/list")
    menus = {row["permission"]: row["id"] for row in all_menus if row.get("permission")}
    menus["root"] = next(row["id"] for row in all_menus if row.get("path") == "/education")
    assert all("edu:org:" + action in menus for action in ACTIONS)
    assert menu_tree_contains(admin.call("/system/auth/get-permission-info")["menus"], "/education")
    Client().call(ORG + "/COLLEGE/page", expect=401)

    dep_a = dept(admin, f"组织验收学院甲 {NONCE}")
    dep_b = dept(admin, f"组织验收学院乙 {NONCE}")
    office_dept = dept(admin, f"组织验收教研室 {NONCE}", dep_a)
    a = create(admin, "COLLEGE", "CollegeA", deptId=dep_a)
    b = create(admin, "COLLEGE", "CollegeB", deptId=dep_b)
    admin.call(ORG + "/COLLEGE/create", {"name": "重复绑定", "code": f"dup-{NONCE}", "deptId": dep_a},
               expect=1_090_001_002)
    admin.call(ORG + "/OFFICE/create", {"name": "异学院部门", "code": f"bad-{NONCE}",
                                        "deptId": office_dept, "collegeId": b}, expect=1_090_002_003)
    office = create(admin, "OFFICE", "Office", collegeId=a, deptId=office_dept)
    major_a = create(admin, "MAJOR", "MajorA", collegeId=a)
    major_b = create(admin, "MAJOR", "MajorB", collegeId=b)
    used_years = {row["entryYear"] for row in admin.call(f"{ORG}/GRADE/page?pageSize=200")["list"]}
    entry_year = next(year for year in range(2050, 1900, -1) if year not in used_years)
    grade = create(admin, "GRADE", "Grade", entryYear=entry_year)
    admin.call(ORG + "/GRADE/create", {"name": "重复年级", "entryYear": entry_year}, expect=1_090_001_002)
    class_a = create(admin, "ADMIN_CLASS", "ClassA", majorId=major_a, gradeLevelId=grade)
    class_b = create(admin, "ADMIN_CLASS", "ClassB", majorId=major_b, gradeLevelId=grade)
    class_row = admin.call(f"{ORG}/ADMIN_CLASS/get?id={class_a}")
    assert class_row["collegeId"] == a and class_row["gradeLevelId"] == grade and class_row["majorName"]
    status(admin, "COLLEGE", a, False, 1_090_002_002)
    status(admin, "MAJOR", major_a, False, 1_090_002_002)
    status(admin, "GRADE", grade, False, 1_090_002_002)
    status(admin, "ADMIN_CLASS", class_a, False)
    status(admin, "MAJOR", major_a, False)
    status(admin, "ADMIN_CLASS", class_a, True, 1_090_002_001)
    status(admin, "COLLEGE", a, False, 1_090_002_002)
    status(admin, "OFFICE", office, False)
    status(admin, "COLLEGE", a, False)
    status(admin, "MAJOR", major_a, True, 1_090_002_001)
    status(admin, "COLLEGE", a, True)
    status(admin, "OFFICE", office, True)
    status(admin, "MAJOR", major_a, True)
    status(admin, "ADMIN_CLASS", class_a, True)
    print("PASS department mapping, unique keys, hierarchy, required parents and reversible stop rules")

    reader = create_role(admin, menus, "viewer", ("list", "query", "stats"))
    writer = create_role(admin, menus, "writer", ("edit", "add", "disable"))
    name, secret, uid = make_user(admin, [reader, writer], "eduorg")
    user = Client().login(name, secret)
    assert user.call(f"{ORG}/COLLEGE/page")["total"] == 0
    assert sum(user.call(ORG + "/statistics").values()) == 0
    for action in ("list", "query", "stats"):
        grant(admin, reader, action, b)
    for action in ("edit", "add", "disable"):
        grant(admin, writer, action, a)
    grant(admin, reader, "query", office, expect=1_090_001_005)
    grant(admin, writer, "stats", a, expect=1_090_001_005)
    grant(admin, reader, "list", b, expect=1_090_001_002)
    accessible = user.call(f"{ORG}/ADMIN_CLASS/page?pageSize=1")
    assert accessible["total"] == 1 and accessible["list"][0]["id"] == class_b
    assert user.call(f"{ORG}/ADMIN_CLASS/page?collegeId={a}")["total"] == 0
    user.call(f"{ORG}/ADMIN_CLASS/get?id={class_a}", expect=1_090_001_000)
    totals = user.call(ORG + "/statistics")
    assert totals["COLLEGE"] == totals["MAJOR"] == totals["ADMIN_CLASS"] == 1 and totals["OFFICE"] == 0
    assert any(row["id"] == grade for row in user.call(f"{ORG}/GRADE/page?pageSize=200")["list"])
    user.call(f"{ORG}/MAJOR/update?id={major_b}", {"name": "跨学院修改", "code": f"MajorB-{NONCE}"}, method="PUT",
              expect=1_090_001_000)
    user.call(f"{ORG}/MAJOR/update?id={major_a}", {"name": f"MajorA updated {NONCE}", "code": f"MajorA-{NONCE}"}, method="PUT")
    user.call(f"{ORG}/GRADE/update?id={grade}", {"name": "共享年级改名"}, method="PUT", expect=403)
    user.call(f"{ORG}/ADMIN_CLASS/create", {"name": "越界班", "code": f"outside-{NONCE}", "majorId": major_b,
                                          "gradeLevelId": grade, "collegeId": a}, expect=1_090_001_000)
    user.call(ORG + "/department-options", expect=403)
    assert not any(option["id"] == dep_b for option in user.call(f"{ORG}/department-options?collegeId={a}"))
    assign_menu(admin, writer, [*writer["menuIds"], menus["edu:scope:grant"]])
    grant(user, writer, "edit", b, expect=403)
    assign_menu(admin, writer)
    role_change = {k: v for k, v in writer.items() if k != "menuIds"}
    admin.call("/system/role/update", dict(role_change, status=1), method="PUT")
    user.call(f"{ORG}/MAJOR/update?id={major_a}", {"name": "停用后写入", "code": f"MajorA-{NONCE}"}, method="PUT", expect=403)
    admin.call("/system/role/update", role_change, method="PUT")
    revoked = admin.call(SCOPES + f"/page?roleId={reader['id']}&permission=edu:org:stats")["list"][0]["id"]
    admin.call(f"{SCOPES}/revoke?id={revoked}", method="PUT")
    assert sum(user.call(ORG + "/statistics").values()) == 0
    grant(admin, reader, "stats", b)
    print("PASS scoped pagination and statistics, mixed roles, forged ownership, self-grant rejection and revocation")

    native_ids = [row["id"] for row in all_menus
                  if (row.get("permission") or "").startswith(("system:role:", "system:user:", "system:permission:", "system:dept:"))]
    bundle = admin.call("/system/tenant-package/create", {
        "name": f"组织隔离验收 {NONCE}", "status": 0,
        "menuIds": list(set(native_ids) | {menus["root"]} | {menus["edu:org:"+x] for x in ACTIONS}
                        | {menus["edu:scope:"+x] for x in ("list","grant","revoke")})})
    other_name, other_pass = "orgtenant" + NONCE, "A" + NONCE + NONCE[:4] + "n"
    second = admin.call("/system/tenant/create", {
        "name": f"教学组织隔离 {NONCE}", "contactName": "本地验收",
        "status": 0, "packageId": bundle, "accountCount": 10, "username": other_name,
        "password": other_pass, "expireTime": int((datetime.now() + timedelta(days=30)).timestamp() * 1000)})
    user.call(f"{ORG}/COLLEGE/page", tenant=second, expect=(403,401))
    admin.call(f"{ORG}/COLLEGE/page", visit=second, expect=(403,401))
    other_admin = Client(second).login(other_name, other_pass)
    other_role = create_role(other_admin, menus, "foreign", ("list", "query", "stats"))
    grant(other_admin, other_role, "list", a, expect=1_090_001_005)
    for action in ("list", "query", "stats"):
        grant(other_admin, other_role, action, 0)
    second_name, second_pass, _ = make_user(other_admin, [other_role], "orgforeign")
    other = Client(second).login(second_name, second_pass)
    assert other.call(f"{ORG}/COLLEGE/page")["total"] == 0
    other.call(f"{ORG}/COLLEGE/get?id={a}", expect=1_090_001_000)
    print("PASS independent tenant data, blocked tenant switching, grant scope rejects foreign college")

    for action in ("list", "query"):
        grant(admin, reader, action, a)
    (ROOT / "organization-browser-fixture.json").write_text(json.dumps({
        "username": name, "password": secret, "collegeA": f"CollegeA {NONCE}", "collegeB": f"CollegeB {NONCE}"
    }, ensure_ascii=False), encoding="utf-8")
    for client in (user, other, other_admin, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
