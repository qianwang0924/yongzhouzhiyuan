"""Verify XLSX parsing, atomic commits and scoped exports against the isolated application."""
import io
import json
import runpy
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from xml.etree import ElementTree as ET
from zipfile import ZipFile, ZIP_DEFLATED

profiles = runpy.run_path(str(Path(__file__).with_name("test-profiles-api.py")))
Client = profiles["Client"]
ROOT = profiles["ROOT"]
NONCE = profiles["NONCE"]
SEED_PASSWORD = profiles["SEED_PASSWORD"]
department = profiles["department"]
create_org = profiles["create_org"]
make_account = profiles["make_account"]
assign_menu = profiles["assign_menu"]
ORG = "/edu/org"
BATCH = "/edu/batches"
NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
ET.register_namespace("", NS)


def raw(client, path, body=None, headers=None):
    headers = {**(headers or {}), "tenant-id": str(client.tenant)}
    if client.token:
        headers["Authorization"] = "Bearer " + client.token
    request = Request("http://127.0.0.1:48080/admin-api" + path, data=body, headers=headers)
    with urlopen(request, timeout=45) as response:
        return response.read()


def workbook(template, records, skip_rows=0):
    source = ZipFile(io.BytesIO(template))
    path = "xl/worksheets/sheet1.xml"
    sheet = ET.fromstring(source.read(path))
    content = sheet.find(f"{{{NS}}}sheetData")
    for index, values in enumerate(records, 2 + skip_rows):
        row = ET.SubElement(content, f"{{{NS}}}row", r=str(index))
        for col, value in zip("ABC", values):
            cell = ET.SubElement(row, f"{{{NS}}}c", r=f"{col}{index}", t="inlineStr")
            ET.SubElement(ET.SubElement(cell, f"{{{NS}}}is"), f"{{{NS}}}t").text = value
    dimension = sheet.find(f"{{{NS}}}dimension")
    if dimension is not None:
        dimension.set("ref", f"A1:C{len(records) + 1 + skip_rows}")
    buffer = io.BytesIO()
    with source, ZipFile(buffer, "w", ZIP_DEFLATED) as output:
        for entry in source.namelist():
            output.writestr(entry, ET.tostring(sheet, encoding="utf-8") if entry == path else source.read(entry))
    return buffer.getvalue()


def preview(client, kind, college, unit, file, create=False, expect=0):
    fields = {"collegeId": college, "createAccounts": str(create).lower()}
    if unit is not None:
        fields["unitId"] = unit
    boundary = "Education-" + NONCE
    body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"data.xlsx\"\r\n"
            "Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\r\n\r\n").encode()
    body += file + f"\r\n--{boundary}--\r\n".encode()
    result = json.loads(raw(client, f"{BATCH}/{kind}/validate?" + urlencode(fields), body,
                            {"Content-Type": f"multipart/form-data; boundary={boundary}"}))
    assert result["code"] == expect, result
    return result.get("data")


def commit(client, ref, expect=0):
    return client.call(f"{BATCH}/commit?id={ref}", method="POST", expect=expect)


def values(file):
    with ZipFile(io.BytesIO(file)) as archive:
        result = []
        for name in ("xl/worksheets/sheet1.xml", "xl/sharedStrings.xml"):
            if name in archive.namelist():
                tree = ET.fromstring(archive.read(name))
                result.extend(node.text for node in tree.iter(f"{{{NS}}}t") if node.text is not None)
        return result


def main():
    assert (ROOT / "backend.mode").read_text() == "verify", "Fixture creation requires edu_verify"
    admin = Client().login("admin", SEED_PASSWORD)
    dept_a, dept_b = [department(admin, "导入部门 " + x + " " + NONCE) for x in ("A", "B")]
    college_a, college_b = [create_org(admin, "COLLEGE", "BatchCollege" + x, deptId=dep)
                            for x, dep in (("A", dept_a), ("B", dept_b))]
    major = create_org(admin, "MAJOR", "BatchMajor", collegeId=college_a)
    used = {row["entryYear"] for row in admin.call(f"{ORG}/GRADE/page?pageSize=200")["list"]}
    grade = create_org(admin, "GRADE", "BatchGrade", entryYear=next(y for y in range(9600, 9000, -1) if y not in used))
    unit = create_org(admin, "ADMIN_CLASS", "BatchClass", majorId=major, gradeLevelId=grade)
    user_a, _, uid_a = make_account(admin, "batcha", dept_a)
    user_b, _, id_b = make_account(admin, "batchb", dept_b)
    late_a, _, _ = make_account(admin, "batchfirst", dept_a)
    late_b, _, late_user = make_account(admin, "batchlate", dept_a)
    browser_user, _, _ = make_account(admin, "batchweb", dept_a)
    foreign_user, _, _ = make_account(admin, "batchforeign", dept_b)
    moved_name, _, moved_id = make_account(admin, "batchmoved", dept_a)
    assert id_b > 0

    teacher_template = raw(admin, BATCH + "/TEACHER/template")
    student_template = raw(admin, BATCH + "/STUDENT/template")
    assert {"用户名", "工号", "职称"} <= set(values(teacher_template))
    assert {"用户名", "学号", "新账号姓名"} <= set(values(student_template))
    preview(admin, "TEACHER", college_a, None, b"wrong", expect=1_090_004_000)
    wrong_kind = workbook(teacher_template, [(user_a, "wrong-" + NONCE, "")])
    preview(admin, "STUDENT", college_a, unit, wrong_kind, expect=1_090_004_000)
    too_many = workbook(teacher_template, [(user_a, "overflow-" + NONCE, "")] * 201)
    preview(admin, "TEACHER", college_a, None, too_many, expect=1_090_004_000)
    duplicate_code = "dupr-" + NONCE
    duplicates = workbook(teacher_template, [(user_a, duplicate_code, ""), (foreign_user, duplicate_code, "")], skip_rows=2)
    invalid = preview(admin, "TEACHER", college_a, None, duplicates)
    assert invalid["status"] == "INVALID" and invalid["issues"][0]["line"] == 5
    commit(admin, invalid["id"], expect=1_090_004_001)
    assert admin.call("/edu/profiles/TEACHER/page?code=" + duplicate_code)["total"] == 0
    print("PASS real templates, bad XLSX and header validation, physical error line and invalid batch rejection")

    ta = "exp-a-" + NONCE
    tb = "exp-b-" + NONCE
    first = preview(admin, "TEACHER", college_a, None, workbook(teacher_template, [(user_a, ta, "助理教授")]))
    assert first["status"] == "READY"
    assert admin.call("/edu/profiles/TEACHER/page?code=" + ta)["total"] == 0
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda _: commit(admin, first["id"]), range(2)))
    assert results[0] == results[1] and results[0]["status"] == "APPLIED", results
    assert admin.call("/edu/profiles/TEACHER/page?code=" + ta)["total"] == 1
    admin.call("/edu/profiles/TEACHER/create", {"userId": id_b, "collegeId": college_b, "code": tb})
    late_code = "late-" + NONCE
    late = preview(admin, "TEACHER", college_a, None,
                   workbook(teacher_template, [(late_a, late_code, ""), (late_b, "late2-" + NONCE, "")]))
    assert late["status"] == "READY"
    admin.call("/edu/profiles/TEACHER/create", {"userId": late_user, "collegeId": college_a, "code": "conflict-" + NONCE})
    commit(admin, late["id"], expect=1_090_004_002)
    assert admin.call("/edu/profiles/TEACHER/page?code=" + late_code)["total"] == 0
    assert admin.call(BATCH + "/get?id=" + str(late["id"]))["status"] == "READY"
    moved_code = "moved-" + NONCE
    moved = preview(admin, "TEACHER", college_a, None, workbook(teacher_template, [(moved_name, moved_code, "")]))
    assert moved["status"] == "READY"
    admin.call("/system/user/update", {"id": moved_id, "username": moved_name, "nickname": "转部门验收",
                  "deptId": dept_b, "postIds": []}, method="PUT")
    commit(admin, moved["id"], expect=1_090_004_002)
    assert admin.call("/edu/profiles/TEACHER/page?code=" + moved_code)["total"] == 0
    print("PASS preview performs no profile writes, concurrent confirmation is idempotent, and changed data causes rollback")

    new_username = "batchnew" + NONCE
    new_code = "student-" + NONCE
    student = preview(admin, "STUDENT", college_a, unit,
                      workbook(student_template, [(new_username, new_code, "导入学生")]), create=True)
    assert student["status"] == "READY"
    assert admin.call("/system/user/page?username=" + new_username)["total"] == 0
    assert commit(admin, student["id"])["createdAccounts"] == 1
    native_account = admin.call("/system/user/page?username=" + new_username)["list"][0]
    profile = admin.call("/edu/profiles/STUDENT/page?code=" + new_code)["list"][0]
    assert native_account["id"] == profile["userId"]
    assert not native_account.get("password") and native_account["deptId"] == dept_a and profile["unitId"] == unit
    print("PASS real native user creation and profile linkage after confirmation")

    menus = admin.call("/system/menu/list")
    menu_ids = {m["permission"]: m["id"] for m in menus if m.get("permission")}
    root = next(m["id"] for m in menus if m.get("path") == "/education")
    actions = ("list", "validate", "commit", "export", "account")
    rid = admin.call("/system/role/create", {"name": "导入验收 " + NONCE, "code": "batcheditor" + NONCE,
                                           "sort": 99, "status": 0})
    assign_menu(admin, {"id": rid, "menuIds": [root] + [menu_ids["edu:batch:" + a] for a in actions]})
    grants = {}
    for action in actions:
        grants[action] = admin.call("/edu/scopes/org/grant", {"roleId": rid, "permission": "edu:batch:" + action,
                                                           "collegeId": college_a})
    name, password, _ = make_account(admin, "batcheditor", dept_a, (rid,))
    scoped = Client().login(name, password)
    assert scoped.call(BATCH + "/page")["total"] == 0
    assert "edu:batch:account" not in scoped.call(BATCH + "/capabilities")
    scoped.call(f"{BATCH}/get?id={first['id']}", expect=1_090_001_000)
    commit(scoped, first["id"], expect=1_090_001_000)
    unauthorized = workbook(student_template, [("batchscoped" + NONCE, "new-" + NONCE, "权限校验")])
    preview(scoped, "STUDENT", college_a, unit, unauthorized, create=True, expect=403)
    preview(scoped, "TEACHER", college_b, None, duplicates, expect=403)
    export = raw(scoped, BATCH + "/profiles/TEACHER/export?code=exp-")
    assert ta in values(export) and tb not in values(export)
    export = raw(scoped, BATCH + "/organizations/COLLEGE/export?keyword=BatchCollege")
    assert f"BatchCollegeA {NONCE}" in values(export) and f"BatchCollegeB {NONCE}" not in values(export)
    test_file = workbook(teacher_template, [(foreign_user, "scoped-" + NONCE, "")])
    blocked = preview(scoped, "TEACHER", college_a, None, test_file)
    assert blocked["status"] == "INVALID"
    admin.call(f"/edu/scopes/org/revoke?id={grants['export']}", method="PUT")
    assert ta not in values(raw(scoped, BATCH + "/profiles/TEACHER/export?code=exp-"))
    admin.call("/edu/scopes/org/grant", {"roleId": rid, "permission": "edu:batch:export", "collegeId": college_a})
    print("PASS owner-only result and commit, account authority, input tenant/college scope, export filtering and immediate revocation")

    native = {m["id"] for m in menus if (m.get("permission") or "").startswith(
        ("system:role:", "system:user:", "system:permission:"))}
    edu = {menu_ids["edu:batch:" + action] for action in actions}
    edu.update(menu_ids["edu:scope:" + action] for action in ("list", "grant", "revoke"))
    package = admin.call("/system/tenant-package/create", {"name": "导入隔离 " + NONCE, "status": 0,
                         "menuIds": list(native | edu | {root})})
    tenant_name, tenant_password = "btnt" + NONCE, token_urlsafe(11)
    tenant = admin.call("/system/tenant/create", {"name": "导入租户 " + NONCE, "contactName": "本地验收",
                        "status": 0, "packageId": package, "accountCount": 10, "username": tenant_name,
                        "password": tenant_password, "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    admin.call(BATCH + "/page", visit=tenant, expect=(401, 403))
    other_admin = Client(tenant).login(tenant_name, tenant_password)
    other_role = other_admin.call("/system/role/create", {"name": "导入隔离 " + NONCE, "code": "bother" + NONCE,
                                 "sort": 99, "status": 0})
    assign_menu(other_admin, {"id": other_role, "menuIds": [root] + [menu_ids["edu:batch:" + a] for a in actions]})
    for action in ("list", "export", "commit"):
        other_admin.call("/edu/scopes/org/grant", {"roleId": other_role, "permission": "edu:batch:" + action, "collegeId": 0})
    other_name, other_password, _ = make_account(other_admin, "batchother", None, (other_role,))
    foreign = Client(tenant).login(other_name, other_password)
    assert foreign.call(BATCH + "/page")["total"] == 0
    foreign.call(f"{BATCH}/get?id={first['id']}", expect=1_090_001_000)
    commit(foreign, first["id"], expect=1_090_001_000)
    assert ta not in values(raw(foreign, BATCH + "/profiles/TEACHER/export"))
    print("PASS separate tenant cannot access, confirm or export another tenant's batch data")

    browser_file = ROOT / "batch-browser-input.xlsx"
    browser_file.write_bytes(workbook(student_template, [(browser_user, "batchweb-" + NONCE, "")]))
    (ROOT / "batch-browser-fixture.json").write_text(json.dumps({"username": name, "password": password,
        "college": "BatchCollegeA " + NONCE, "adminClass": "BatchClass " + NONCE,
        "code": "batchweb-" + NONCE, "file": str(browser_file)}, ensure_ascii=False), encoding="utf-8")
    for client in (foreign, other_admin, scoped, admin):
        client.call("/system/auth/logout", method="POST")


if __name__ == "__main__":
    main()
