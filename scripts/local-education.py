"""Run the packaged platform on loopback using a dedicated MySQL and Redis."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import time
from zipfile import ZipFile
from urllib.error import URLError
from urllib.request import Request, urlopen


REPO = Path(__file__).resolve().parents[1]
BACKEND = REPO / "ruoyi-vue-pro-master"
UI = REPO / "frontend"
LOOPBACK = "127.0.0.1"
DB_PORT, REDIS_PORT, API_PORT, UI_PORT = 33326, 36399, 48080, 15173
NO_WINDOW = subprocess.CREATE_NO_WINDOW


def wait_for(probe, timeout=90):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            if probe():
                return
        except (OSError, URLError, subprocess.CalledProcessError):
            pass
        time.sleep(1)
    raise SystemExit("Service failed to become ready. Inspect logs in the instance directory.")


def listening(port):
    with socket.socket() as client:
        client.settimeout(1)
        return client.connect_ex((LOOPBACK, port)) == 0


def spawn(args, root, name, env=None, cwd=None):
    with (root / (name + ".log")).open("ab") as log:
        return subprocess.Popen(args, cwd=cwd or root, env=env, stdout=log, stderr=subprocess.STDOUT,
                                creationflags=NO_WINDOW)


def mysql(client, password, sql=None, database=None, script=None):
    env = dict(os.environ, MYSQL_PWD=password)
    args = [str(client), "--no-defaults", "--protocol=TCP", f"--host={LOOPBACK}", f"--port={DB_PORT}",
            "--user=root", "--default-character-set=utf8mb4", "--batch", "--skip-column-names"]
    if database:
        args.append(f"--database={database}")
    if sql is not None:
        args.extend(["--execute", sql])
    if script:
        with script.open("rb") as source:
            subprocess.run(args, stdin=source, env=env, check=True, creationflags=NO_WINDOW)
        return ""
    return subprocess.run(args, env=env, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          encoding="utf-8", creationflags=NO_WINDOW).stdout.strip()


def prepare_dir(root):
    marker = root / ".education-runtime"
    if root.exists():
        if not marker.is_file():
            raise SystemExit("The instance directory already exists without the education marker.")
    else:
        root.mkdir()
        me = subprocess.check_output(["whoami", "/user", "/fo", "csv", "/nh"], text=True,
                                     creationflags=NO_WINDOW).strip().split(",")[-1].strip('"')
        subprocess.run(["icacls", str(root), "/inheritance:r", "/grant:r",
                        f"*{me}:(OI)(CI)F", "*S-1-5-18:(OI)(CI)F"], stdout=subprocess.DEVNULL,
                       check=True, creationflags=NO_WINDOW)
        marker.touch()
    return root


def request(path, data=None, method=None, token=None, check=True):
    headers = {"tenant-id": "1"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    body = None
    if data is not None:
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    req = Request(f"http://{LOOPBACK}:{API_PORT}/admin-api{path}", body, headers, method=method)
    with urlopen(req, timeout=10) as res:
        result = json.load(res)
    if check and result.get("code") != 0:
        raise SystemExit(f"{path}: {result.get('msg', 'request failed')}")
    return result


def configure_local_file_storage(token):
    rows = request("/infra/file-config/page?pageSize=200", token=token)["data"]["list"]
    master = next((item for item in rows if item["master"]), None)
    database = next((item for item in rows if item["id"] == 4 and item["storage"] == 1
                     and item["config"].get("domain") == f"http://{LOOPBACK}:{API_PORT}"), None)
    if master and master["id"] == 22 and master["name"] == "七牛存储器（示例）" and database:
        request(f"/infra/file-config/update-master?id={database['id']}", method="PUT", token=token)
        print("Local file storage uses the bundled database driver.")


def rotate_admin(root):
    credential_file = root / "local-admin.txt"
    if not credential_file.exists():
        if not os.getenv("EDU_DEPLOY_SEED_PASSWORD"):
            raise SystemExit("Set EDU_DEPLOY_SEED_PASSWORD for the first local deployment.")
        new_password = secrets.token_urlsafe(12)
        credential_file.write_text(
            f"Tenant: 芋道源码\nUsername: admin\nPassword: {new_password}\n", encoding="utf-8")
    new_password = credential_file.read_text(encoding="utf-8").split("Password: ", 1)[1].strip()
    login = request("/system/auth/login", {"username": "admin", "password": new_password}, check=False)
    if login.get("code") != 0:
        old_password = os.getenv("EDU_DEPLOY_SEED_PASSWORD")
        if not old_password:
            raise SystemExit("Set EDU_DEPLOY_SEED_PASSWORD to complete local administrator initialization.")
        token = request("/system/auth/login", {"username": "admin", "password": old_password})["data"]["accessToken"]
        request("/system/user/profile/update-password", {"oldPassword": old_password, "newPassword": new_password},
                method="PUT", token=token)
        login = request("/system/auth/login", {"username": "admin", "password": new_password})
    token = login["data"]["accessToken"]
    try:
        menus = request("/system/auth/get-permission-info", token=token)["data"]["menus"]
        if not any(m.get("path") == "/education" for m in menus):
            raise SystemExit("The teaching menu was not loaded by the local administrator.")
        request("/edu/calendar/years/page?pageNo=1&pageSize=10", token=token)
        configure_local_file_storage(token)
    finally:
        request("/system/auth/logout", method="POST", token=token)
    print(f"Local administrator credentials: {credential_file}")


def stop_backend(root):
    path = root / "backend.pid"
    if not path.exists():
        return
    pid = int(path.read_text())
    shell = "powershell.exe"
    command_line = subprocess.check_output([shell, "-NoProfile", "-Command",
        f"(Get-CimInstance Win32_Process -Filter 'ProcessId={pid}').CommandLine"],
        encoding="utf-8", errors="replace", creationflags=NO_WINDOW)
    if command_line.strip():
        marker = f"--education.local.instance={root}"
        if marker not in command_line:
            raise SystemExit("Backend PID does not belong to this deployment.")
        subprocess.run(["taskkill", "/PID", str(pid), "/F"], check=True, creationflags=NO_WINDOW)
        wait_for(lambda: not listening(API_PORT), 20)
    path.unlink()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", choices=["verify", "local", "stop-app"], default="local")
    parser.add_argument("--instance", type=Path, default=Path("C:/Temp/yudao-education-local"))
    parser.add_argument("--mysql-bin", type=Path, default=Path("C:/Program Files/MySQL/MySQL Server 8.0/bin"))
    parser.add_argument("--redis-bin", type=Path, default=Path("D:/redis"))
    parser.add_argument("--java", type=Path)
    parser.add_argument("--node", type=Path)
    parser.add_argument("--prepare-only", action="store_true")
    args = parser.parse_args()
    root = prepare_dir(args.instance.resolve())
    if args.mode == "stop-app":
        stop_backend(root)
        return
    jar = BACKEND / "yudao-server/target/yudao-server.jar"
    vite = UI / "node_modules/vite/bin/vite.js"
    if not args.prepare_only and (not jar.is_file() or not (UI / "dist/index.html").is_file() or not vite.is_file()):
        raise SystemExit("Build the backend and workspace frontend before deployment.")
    java = str(args.java or Path(os.environ.get("JAVA_HOME", "")) / "bin" / "java.exe")
    node = str(args.node or "node.exe")
    db = "edu_verify" if args.mode == "verify" else "edu_local"
    creds = root / "services.json"
    if not creds.exists():
        creds.write_text(json.dumps({"mysql": secrets.token_hex(20), "redis": secrets.token_hex(20)}), encoding="utf-8")
    passwords = json.loads(creds.read_text(encoding="utf-8"))
    mysql_data = root / "mysql-data"
    mysql_server = args.mysql_bin / "mysqld.exe"
    mysql_client = args.mysql_bin / "mysql.exe"
    db_args = [mysql_server, "--no-defaults", f"--datadir={mysql_data}"]
    fresh_mysql = not mysql_data.exists()
    if fresh_mysql:
        if listening(DB_PORT):
            raise SystemExit("Dedicated MySQL port is already occupied.")
        subprocess.run([*db_args, "--initialize-insecure"], check=True, creationflags=NO_WINDOW)
    if not listening(DB_PORT):
        spawn([*db_args, "--console", f"--bind-address={LOOPBACK}", f"--port={DB_PORT}",
               "--mysqlx=0", "--skip-log-bin"], root, "mysql")
    mysql_pass = passwords["mysql"]
    if fresh_mysql:
        wait_for(lambda: Path(mysql(mysql_client, "", "SELECT @@datadir")).resolve() == mysql_data)
        mysql(mysql_client, "", f"ALTER USER 'root'@'localhost' IDENTIFIED BY '{mysql_pass}'")
    wait_for(lambda: Path(mysql(mysql_client, mysql_pass, "SELECT @@datadir")).resolve() == mysql_data)

    redis_env = dict(os.environ, REDISCLI_AUTH=passwords["redis"])
    if not listening(REDIS_PORT):
        config = root / "redis.conf"
        config.write_text(f"bind {LOOPBACK}\nport {REDIS_PORT}\nrequirepass {passwords['redis']}\n"
                          f'dir "{root.as_posix()}"\nappendonly yes\n', encoding="ascii")
        spawn([args.redis_bin / "redis-server.exe", config], root, "redis")

    def redis_ready():
        result = subprocess.run([args.redis_bin / "redis-cli.exe", "-h", LOOPBACK, "-p", str(REDIS_PORT), "PING"],
                                env=redis_env, capture_output=True, text=True, creationflags=NO_WINDOW)
        return result.stdout.strip() == "PONG"

    wait_for(redis_ready)
    mysql(mysql_client, mysql_pass, f"CREATE DATABASE IF NOT EXISTS {db} CHARACTER SET utf8mb4")
    sql = BACKEND / "sql/mysql"
    bootstrap = root / f"{db}.bootstrap"
    if not bootstrap.exists():
        tables = mysql(mysql_client, mysql_pass, f"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='{db}'")
        if int(tables):
            raise SystemExit(f"{db} already contains tables without a verified bootstrap marker.")
        for file in ["ruoyi-vue-pro.sql", "quartz.sql"]:
            mysql(mysql_client, mysql_pass, database=db, script=sql / file)
        bootstrap.touch()
    migrations = sorted((sql / "education").glob("V[0-9][0-9][0-9]__*.sql"))
    if not migrations:
        raise SystemExit("No education migrations were found.")
    for _ in range(2 if args.mode == "verify" else 1):
        for migration in migrations:
            mysql(mysql_client, mysql_pass, database=db, script=migration)
    if args.prepare_only:
        print(f"Prepared isolated database {db} and Redis.")
        return

    if listening(API_PORT):
        raise SystemExit("The backend port is occupied. Stop the prior application with --mode stop-app.")
    # Keep the running Windows process on an immutable copy so Maven can repackage target/.
    with ZipFile(jar) as archive:
        if "BOOT-INF/classes/application.yaml" not in archive.namelist():
            raise SystemExit("The server jar must be repackaged before deployment.")
    with jar.open("rb") as artifact:
        checksum = hashlib.file_digest(artifact, "sha256").hexdigest()[:16]
    release_dir = root / "releases"
    release_dir.mkdir(exist_ok=True)
    runtime_jar = release_dir / f"yudao-server-{checksum}.jar"
    if not runtime_jar.exists():
        temporary_jar = runtime_jar.with_suffix(".pending")
        shutil.copy2(jar, temporary_jar)
        temporary_jar.replace(runtime_jar)
    app_env = dict(os.environ, SPRING_REDIS_PASSWORD=passwords["redis"],
                   SPRING_DATASOURCE_DYNAMIC_DATASOURCE_MASTER_PASSWORD=mysql_pass,
                   SPRING_DATASOURCE_DYNAMIC_DATASOURCE_SLAVE_PASSWORD=mysql_pass)
    app_env.pop("EDU_DEPLOY_SEED_PASSWORD", None)
    jdbc = f"jdbc:mysql://{LOOPBACK}:{DB_PORT}/{db}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai"
    backend = spawn([java, "-jar", runtime_jar, f"--education.local.instance={root}",
                     f"--server.address={LOOPBACK}", f"--server.port={API_PORT}",
                     f"--spring.datasource.dynamic.datasource.master.url={jdbc}",
                     f"--spring.datasource.dynamic.datasource.slave.url={jdbc}",
                     "--spring.datasource.dynamic.datasource.master.username=root",
                     "--spring.datasource.dynamic.datasource.slave.username=root",
                     f"--spring.redis.host={LOOPBACK}", f"--spring.redis.port={REDIS_PORT}",
                     f"--spring.redis.database={1 if args.mode == 'verify' else 0}",
                     "--spring.quartz.auto-startup=false", "--spring.boot.admin.client.enabled=false",
                     "--yudao.security.mock-enable=false", "--yudao.captcha.enable=true", "--yudao.captcha.risk-only=true",
                     "--yudao.access-log.enable=true", f"--yudao.profile={root / 'files'}",
                     f"--logging.file.name={root / 'application.log'}"], root, "backend", app_env)
    (root / "backend.pid").write_text(str(backend.pid))
    (root / "backend.mode").write_text(args.mode)
    wait_for(lambda: request("/system/auth/get-permission-info", check=False).get("code") == 401)
    if not listening(UI_PORT):
        spawn([node, vite, "preview", "--host", LOOPBACK, "--port", str(UI_PORT), "--strictPort",
               "--mode", "env.local"], root, "frontend", cwd=UI)
    wait_for(lambda: listening(UI_PORT))
    if args.mode == "local":
        rotate_admin(root)
    elif seed_password := os.getenv("EDU_DEPLOY_SEED_PASSWORD"):
        token = request("/system/auth/login", {"username": "admin", "password": seed_password})["data"]["accessToken"]
        try:
            configure_local_file_storage(token)
        finally:
            request("/system/auth/logout", method="POST", token=token)
    print(f"UI http://{LOOPBACK}:{UI_PORT}  API http://{LOOPBACK}:{API_PORT}/admin-api  Database {db}")


if __name__ == "__main__":
    main()
