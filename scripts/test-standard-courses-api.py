"""Verify the school-level standard course catalog against the disposable deployment."""
import re
import runpy
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_urlsafe

h = runpy.run_path(str(Path(__file__).with_name("test-s3-runs-api.py")))
ROOT, Client, N, PASSWORD = (h[key] for key in ("ROOT", "Client", "N", "PASSWORD"))
PATH = "/edu/standard-courses"


def main():
    assert (ROOT / "backend.mode").read_text() == "verify"
    admin = Client().login("admin", PASSWORD)
    menu = {row["permission"]: row["id"] for row in admin.call("/system/menu/list") if row.get("permission")}
    read_id = menu["edu:standard-course:query"]
    role = h["role"](admin, menu, "stdreadonly", ("edu:standard-course:query",))
    user, secret, _ = h["make_account"](admin, "stdreader", None, (role,))
    reader = Client().login(user, secret)
    name = "标准课程 网络互联 " + N
    fields = {"name": name, "category": "专业核心", "credits": 3.5, "referenceHours": 56}
    reader.call(PATH, fields, expect=403)
    identifier = admin.call(PATH, fields)
    record = reader.call(PATH + "?keyword=" + N)["list"][0]
    assert record["id"] == identifier and re.fullmatch("STD-[0-9A-F]{20}", record["code"])
    admin.call(f"{PATH}?id={identifier}", dict(fields, referenceHours=64))
    assert reader.call(PATH + "?keyword=" + N)["list"][0]["referenceHours"] == 64
    admin.call(f"{PATH}/state?id={identifier}&status=1", method="PUT")
    assert reader.call(PATH + f"?keyword={N}&status=0")["total"] == 0
    assert reader.call(PATH + f"?keyword={N}&status=1")["list"][0]["code"] == record["code"]
    admin.call(f"{PATH}/state?id={identifier}&status=0", method="PUT")

    package = admin.call("/system/tenant-package/create", {"name": "标准课程隔离 " + N, "status": 0,
        "menuIds": [read_id, menu["edu:standard-course:edit"]]})
    foreign_user, foreign_pw = "stdfgn" + N, token_urlsafe(10)
    tenant = admin.call("/system/tenant/create", {"name": "标准课程租户 " + N, "contactName": "隔离验收", "status": 0,
        "packageId": package, "accountCount": 5, "username": foreign_user, "password": foreign_pw,
        "expireTime": int((datetime.now() + timedelta(days=7)).timestamp() * 1000)})
    foreign = Client(tenant).login(foreign_user, foreign_pw)
    assert foreign.call(PATH + "?keyword=" + N)["total"] == 0
    foreign.call(f"{PATH}/state?id={identifier}&status=1", method="PUT", expect=1_090_001_000)
    for actor in (foreign, reader, admin):
        actor.call("/system/auth/logout", method="POST")
    print("PASS standard course create, generated code, editing, state filter, read-only role and tenant isolation")


if __name__ == "__main__":
    main()
