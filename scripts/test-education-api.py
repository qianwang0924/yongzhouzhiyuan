"""Run teaching CRUD and real RBAC regressions against the disposable verify profile."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
import json
import os
from pathlib import Path
import secrets
from urllib.request import Request, urlopen

ROOT = Path(os.environ.get("EDU_INSTANCE_DIR", "C:/Temp/yudao-education-local"))
BASE = "http://127.0.0.1:48080/admin-api"
SEED_PASSWORD = os.environ["EDU_DEPLOY_SEED_PASSWORD"]
NONCE = secrets.token_hex(4)
ALL = ["list", "query", "add", "edit", "activate", "archive"]


class Client:
    def __init__(self, tenant=1, token=None):
        self.tenant = tenant
        self.token = token

    def call(self, path, data=None, method=None, expect=0, tenant=None, visit=None):
        headers = {"tenant-id": str(self.tenant if tenant is None else tenant)}
        if visit is not None:
            headers["visit-tenant-id"] = str(visit)
        if self.token:
            headers["Authorization"] = "Bearer " + self.token
        body = None
        if data is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        request = Request(BASE + path, body, headers, method=method)
        with urlopen(request, timeout=20) as response:
            result = json.load(response)
        codes = expect if isinstance(expect, tuple) else (expect,)
        assert result.get("code") in codes, f"{path}: expected {expect}, got {result.get('code')} {result.get('msg')}"
        return result.get("data")

    def login(self, username, password):
        self.token = self.call("/system/auth/login", {"username": username, "password": password})["accessToken"]
        return self


def permission(name):
    return "edu:calendar:" + name


def menu_tree_contains(data, route):
    return any(item.get("path") == route or menu_tree_contains(item.get("children") or [], route) for item in data)


def make_role(client, code, actions, menus):
    role = {"name": f"验收 {code} {NONCE}", "code": code + NONCE, "sort": 99, "status": 0}
    rid = client.call("/system/role/create", role)
    return dict(role, id=rid, menuIds=ids_for(actions, menus))


def ids_for(actions, menus):
    return [menus["root"], *[menus[permission(action)] for action in actions]]


def assign_menu(client, role, menu_ids=None):
    client.call("/system/permission/assign-role-menu", {
        "roleId": role["id"], "menuIds": role["menuIds"] if menu_ids is None else menu_ids})


def make_user(client, roles, prefix):
    name, password = prefix + NONCE, secrets.token_urlsafe(10)
    uid = client.call("/system/user/create", {
        "username": name, "nickname": "本地教学验收", "password": password, "postIds": []})
    client.call("/system/permission/assign-user-role", {"userId": uid, "roleIds": [r["id"] for r in roles]})
    return name, password, uid


def grant(client, role, action, year, expect=0, **kwargs):
    return client.call("/edu/scopes/grant", {"roleId": role["id"], "academicYearId": year,
                                            "permission": permission(action), **kwargs}, expect=expect)


def year_data(label):
    return {"code": f"{label}-{NONCE}", "name": f"教学验收 {label} {NONCE}",
            "startsAt": "2026-09-01", "endsAt": "2027-08-31"}


def term_data(year, label):
    return dict(year_data(label), academicYearId=year, endsAt="2027-02-01")


def endpoint(path):
    return "/edu/calendar/" + path


def main():
    assert (ROOT / "backend.mode").read_text() == "verify", "Fixture creation requires the verify profile"
    admin = Client().login("admin", SEED_PASSWORD)
    menus = {}
    native_ids = []
    for item in admin.call("/system/menu/list"):
        key = item.get("permission") or ""
        if key.startswith("edu:"):
            menus[key] = item["id"]
        if item.get("path") == "/education":
            menus["root"] = item["id"]
        if key.startswith(("system:role:", "system:user:", "system:permission:")):
            native_ids.append(item["id"])
    assert {"root", "edu:scope:list", "edu:scope:grant", "edu:scope:revoke",
            *[permission(action) for action in ALL]} <= menus.keys()
    assert menu_tree_contains(admin.call("/system/auth/get-permission-info")["menus"], "/education")
    Client().call(endpoint("years/page"), expect=401)

    a = admin.call(endpoint("years/create"), year_data("A"))
    b = admin.call(endpoint("years/create"), year_data("B"))
    c = admin.call(endpoint("years/create"), year_data("C"))
    admin.call(endpoint("years/create"), year_data("A"), expect=1_090_001_002)
    admin.call(endpoint("years/create"), dict(year_data("Invalid"), endsAt="2026-09-01"), expect=1_090_001_001)
    admin.call(endpoint("semesters/create"), dict(term_data(a, "Outside"), endsAt="2028-01-01"), expect=1_090_001_001)
    ta = admin.call(endpoint("semesters/create"), term_data(a, "A1"))
    tb = admin.call(endpoint("semesters/create"), term_data(b, "B1"))
    admin.call(endpoint(f"years/archive?id={a}"), method="PUT", expect=1_090_001_004)
    admin.call(endpoint(f"years/update?id={a}"), dict(year_data("A"), endsAt="2027-01-01"), method="PUT",
               expect=1_090_001_001)
    admin.call(endpoint(f"semesters/current?id={ta}"), method="PUT", expect=1_090_001_003)
    for term in [ta, tb]:
        admin.call(endpoint(f"semesters/enabled?id={term}&enabled=true"), method="PUT")
    admin.call(endpoint(f"semesters/current?id={ta}"), method="PUT")
    admin.call(endpoint(f"semesters/current?id={tb}"), method="PUT")
    active = admin.call(endpoint("semesters/page?pageSize=200"))
    assert [row["id"] for row in active["list"] if row["currentFlag"]] == [tb]
    with ThreadPoolExecutor(max_workers=2) as pool:
        attempts = [pool.submit(admin.call, endpoint(f"semesters/current?id={tid}"), method="PUT",
                                expect=(0, 1_090_001_006)) for tid in (ta, tb)]
        for attempt in attempts:
            attempt.result()
    active = admin.call(endpoint("semesters/page?pageSize=200"))
    assert len([row for row in active["list"] if row["currentFlag"]]) == 1
    admin.call(endpoint(f"semesters/current?id={tb}"), method="PUT")
    print("PASS calendar CRUD, chronological validation, duplicate handling, and concurrent current semester")

    reader = make_role(admin, "reader", ["list", "query"], menus)
    writer = make_role(admin, "writer", ["edit", "activate", "archive"], menus)
    for role in (reader, writer):
        assign_menu(admin, role)
    username, password, user_id = make_user(admin, (reader, writer), "eduverify")
    user = Client().login(username, password)
    assert menu_tree_contains(user.call("/system/auth/get-permission-info")["menus"], "/education")
    assert user.call(endpoint("years/page"))["total"] == 0
    user.call(endpoint("years/create"), year_data("Denied"), expect=403)
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT", expect=403)
    user.call("/edu/scopes/grant", {
        "roleId": writer["id"], "permission": permission("edit"), "academicYearId": b}, expect=403)
    assign_menu(admin, writer, [*writer["menuIds"], menus["edu:scope:grant"]])
    user.call("/edu/scopes/grant", {
        "roleId": writer["id"], "permission": permission("edit"), "academicYearId": b}, expect=403)
    assign_menu(admin, writer)
    for year in (a, b):
        grant(admin, reader, "list", year)
        grant(admin, reader, "query", year)
    grant(admin, writer, "query", a, expect=1_090_001_005)
    grant(admin, writer, "activate", a)
    grant(admin, writer, "archive", a)
    edit_grant = grant(admin, writer, "edit", a, expiresOn="2028-12-31")
    grant(admin, writer, "edit", a, expect=1_090_001_002)
    page = user.call(endpoint("years/page?pageNo=1&pageSize=1"))
    assert page["total"] == 2 and len(page["list"]) == 1
    page2 = user.call(endpoint("years/page?pageNo=2&pageSize=1"))
    assert {page["list"][0]["id"], page2["list"][0]["id"]} == {a, b}
    user.call(endpoint(f"years/get?id={b}"))
    user.call(endpoint(f"years/get?id={c}"), expect=403)
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT")
    user.call(endpoint(f"years/update?id={b}"), year_data("B"), method="PUT", expect=403)
    user.call(endpoint(f"semesters/update?id={tb}"), term_data(b, "B1"), method="PUT", expect=1_090_001_000)
    user.call(endpoint(f"semesters/current?id={ta}"), method="PUT", expect=403)
    user.call(endpoint(f"semesters/enabled?id={ta}&enabled=false"), method="PUT")
    user.call(endpoint(f"semesters/enabled?id={ta}&enabled=true"), method="PUT")
    admin.call(f"/edu/scopes/revoke?id={edit_grant}", method="PUT")
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT", expect=403)
    assert user.call(endpoint("years/page"))["total"] == 2
    grant(admin, writer, "edit", a)
    assign_menu(admin, writer, ids_for(["activate", "archive"], menus))
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT", expect=403)
    assign_menu(admin, writer)
    update_role = {k: v for k, v in writer.items() if k != "menuIds"}
    admin.call("/system/role/update", dict(update_role, status=1), method="PUT")
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT", expect=403)
    admin.call("/system/role/update", update_role, method="PUT")
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT")
    admin.call("/system/permission/assign-user-role", {"userId": user_id, "roleIds": [reader["id"]]})
    user.call(endpoint(f"years/update?id={a}"), year_data("A"), method="PUT", expect=403)
    admin.call("/system/permission/assign-user-role", {"userId": user_id, "roleIds": [reader["id"], writer["id"]]})
    print("PASS custom roles, SQL pagination scope, no cross-role mixing, and immediate revocation/disable")

    package = admin.call("/system/tenant-package/create", {
        "name": f"教学隔离验收 {NONCE}", "status": 0, "menuIds": list(set(menus.values()) | set(native_ids))})
    secondary_name, secondary_pass = "edutenant" + NONCE, secrets.token_urlsafe(10)
    second = admin.call("/system/tenant/create", {"name": f"隔离验证 {NONCE}", "contactName": "本地验收",
              "status": 0, "packageId": package, "accountCount": 10, "username": secondary_name,
              "password": secondary_pass, "expireTime": int((datetime.now() + timedelta(days=30)).timestamp() * 1000)})
    user.call(endpoint("years/page"), tenant=second, expect=(403, 401))
    user.call(endpoint("years/page"), visit=second, expect=(403, 401))
    admin.call(endpoint("years/page"), visit=second, expect=(403, 401))
    second_admin = Client(second).login(secondary_name, secondary_pass)
    second_role = make_role(second_admin, "calendar", ["list", "query", "add", "edit"], menus)
    assign_menu(second_admin, second_role)
    second_user, second_password, _ = make_user(second_admin, (second_role,), "eduother")
    for action in ("list", "query", "add", "edit"):
        grant(second_admin, second_role, action, 0)
    other = Client(second).login(second_user, second_password)
    assert other.call(endpoint("years/page"))["total"] == 0
    other.call(endpoint(f"years/get?id={a}"), expect=1_090_001_000)
    cy = other.call(endpoint("years/create"), year_data("A"))
    assert cy != a and other.call(endpoint("years/page"))["total"] == 1
    user.call(endpoint(f"years/get?id={cy}"), expect=403)
    print("PASS tenant filter, visit-tenant boundary, independent calendar and per-tenant uniqueness")

    user.call(endpoint(f"semesters/archive?id={ta}"), method="PUT")
    user.call(endpoint(f"semesters/update?id={ta}"), term_data(a, "Archived"), method="PUT", expect=1_090_001_003)
    user.call(endpoint(f"years/archive?id={a}"), method="PUT")
    assert user.call(endpoint(f"years/get?id={a}"))["status"] == 2
    ui_year = admin.call(endpoint("years/create"), year_data("Browser"))
    grant(admin, reader, "list", ui_year)
    grant(admin, writer, "edit", ui_year)
    browser = dict(username=username, password=password, year=year_data("Browser")["name"], roleName=reader["name"])
    (ROOT / "browser-fixture.json").write_text(json.dumps(browser, ensure_ascii=False), encoding="utf-8")
    for client in (user, other, second_admin, admin):
        client.call("/system/auth/logout", method="POST")
    print("PASS archive protection and fixture for real browser regression")


if __name__ == "__main__":
    main()
