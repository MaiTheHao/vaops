from __future__ import annotations

import json
import urllib.error
import urllib.request
from http.cookiejar import CookieJar

from pipeline.registry import pipe
from pipes.db import hard_cleanup_qa

ROLE_CODE_EXPR = (
    'any((r if isinstance(r,str) else (r.get("code") or r.get("name"))) == CODE '
    'for r in d["roles"])'
)
PERM_CODE_EXPR = (
    'any((p if isinstance(p,str) else (p.get("code") or '
    '(str(p.get("resource",""))+":"+str(p.get("action",""))))) == CODE '
    'for p in d["permissions"])'
)
DASH_EXPR = (
    'isinstance(d.get("userStats"), dict) and '
    'd["userStats"].get("total", -1) >= 20 and '
    'd["userStats"].get("active", -1) >= 18 and '
    'd["userStats"].get("inactive", -1) >= 2 and '
    '(d["userStats"].get("active", 0) + d["userStats"].get("inactive", 0)) '
    '== d["userStats"].get("total") and '
    'd.get("roleCount", -1) >= 4 and '
    'd.get("permissionCount", -1) >= 27 and '
    'isinstance(d.get("roleDistribution"), list) and '
    'all(isinstance(r, dict) and "roleCode" in r and "userCount" in r '
    'and "percentage" in r and "roleName" in r for r in d["roleDistribution"]) and '
    'isinstance(d.get("recentUsers"), list) and 1 <= len(d["recentUsers"]) <= 5 and '
    'isinstance(d.get("recentLogins"), list) and 1 <= len(d["recentLogins"]) <= 5'
)


class Session:
    def __init__(self, base_url):
        self.base_url = base_url.rstrip("/")
        self.jar = CookieJar()
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(self.jar)
        )

    def has_auth_cookie(self):
        return any(
            cookie.name in ("access_token", "refresh_token") for cookie in self.jar
        )

    def request(self, method, path, body=None, headers=None):
        request_headers = dict(headers or {})
        data = None
        if body is not None:
            data = body.encode("utf-8") if isinstance(body, str) else body
            request_headers.setdefault("Content-Type", "application/json")
        request = urllib.request.Request(
            f"{self.base_url}{path}",
            data=data,
            headers=request_headers,
            method=method,
        )
        try:
            with self.opener.open(request, timeout=20) as response:
                return response.status, response.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as error:
            try:
                payload = (
                    error.read().decode("utf-8", errors="replace") if error.fp else ""
                )
            except Exception:
                payload = ""
            return error.code, payload
        except Exception:
            return 0, ""


def _sessions(ctx):
    if "verify_sessions" not in ctx.state:
        base_url = ctx.settings["base_url"]
        ctx.state["verify_sessions"] = {
            "anon": Session(base_url),
            "admin": Session(base_url),
            "manager": Session(base_url),
            "operator": Session(base_url),
            "user": Session(base_url),
        }
    return ctx.state["verify_sessions"]


def _pass(ctx, description):
    ctx.state["verify_pass"] = ctx.state.get("verify_pass", 0) + 1
    ctx.log(f"PASS  {description}")


def _fail(ctx, description, detail=""):
    ctx.state["verify_fail"] = ctx.state.get("verify_fail", 0) + 1
    suffix = f" -- {detail}" if detail else ""
    ctx.log(f"FAIL  {description}{suffix}")


def _check_status(ctx, description, expected, actual):
    if actual == expected:
        _pass(ctx, f"{description} [{expected}]")
    else:
        _fail(ctx, description, f"expected {expected}, got {actual if actual else 'none'}")


def _jget(payload, expr):
    try:
        document = json.loads(payload)
        value = eval(expr, {"d": document, "json": json})
    except Exception:
        return None
    if value is None:
        return None
    if isinstance(value, bool):
        return "true" if value else "false"
    return str(value)


def _check_json(ctx, description, payload, expr):
    try:
        document = json.loads(payload)
    except Exception as error:
        _fail(ctx, description, f"invalid JSON: {error}")
        return
    try:
        ok = eval(expr, {"d": document, "json": json})
    except Exception as error:
        _fail(ctx, description, f"eval error: {error}")
        return
    if ok:
        _pass(ctx, description)
    else:
        _fail(ctx, description, f"expression false: {expr}")


def _check_contains(ctx, description, payload, needle):
    if needle in payload:
        _pass(ctx, description)
    else:
        _fail(ctx, description, f"missing '{needle}'")


def _has_role_expr(code):
    return ROLE_CODE_EXPR.replace("CODE", json.dumps(code))


def _has_perm_expr(code):
    return PERM_CODE_EXPR.replace("CODE", json.dumps(code))


def _cleanup_qa(ctx):
    try:
        admin = Session(ctx.settings["base_url"])
        code, _ = admin.request(
            "POST",
            "/api/v1/iam/auth/login",
            json.dumps({"accountName": "admin", "password": "Admin@123"}),
        )
        if code == 200:
            code, body = admin.request(
                "GET", "/api/v1/iam/users?keyword=qa.tester&size=20"
            )
            if code == 200:
                ids = _jget(
                    body,
                    '",".join(str(u.get("id")) for u in d.get("content", []) '
                    'if u.get("accountName") == "qa.tester")',
                ) or ""
                for user_id in (part for part in ids.split(",") if part):
                    admin.request("DELETE", f"/api/v1/iam/users/{user_id}")

            code, body = admin.request("GET", "/api/v1/iam/roles/all")
            if code == 200:
                ids = _jget(
                    body,
                    '",".join(str(r.get("id")) for r in d if r.get("code") == "QA_TEST")',
                ) or ""
                for role_id in (part for part in ids.split(",") if part):
                    admin.request("DELETE", f"/api/v1/iam/roles/{role_id}")

            code, body = admin.request("GET", "/api/v1/iam/permissions/all")
            if code == 200:
                ids = _jget(
                    body,
                    '",".join(str(p.get("id")) for p in d '
                    'if p.get("resource") == "QA")',
                ) or ""
                for permission_id in (part for part in ids.split(",") if part):
                    admin.request(
                        "DELETE", f"/api/v1/iam/permissions/{permission_id}"
                    )
    except Exception:
        pass
    finally:
        hard_cleanup_qa(ctx)


@pipe("verify.cleanup_qa")
def verify_cleanup_qa(ctx):
    _cleanup_qa(ctx)


@pipe("verify.unauth")
def verify_unauth(ctx):
    ctx.log(f"== Verify mock backend at {ctx.settings['base_url'].rstrip('/')} ==")
    anon = _sessions(ctx)["anon"]
    code, _ = anon.request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "unauth GET /profile -> 401", 401, code)
    code, _ = anon.request("GET", "/api/v1/iam/dashboard/summary")
    _check_status(ctx, "unauth GET /dashboard/summary -> 401", 401, code)


@pipe("verify.cors")
def verify_cors(ctx):
    anon = _sessions(ctx)["anon"]
    for origin in ("http://localhost:9002", "http://127.0.0.1:9002"):
        cors_code, _ = anon.request(
            "OPTIONS",
            "/api/v1/iam/users/c0000000-0000-0000-0000-000000000004/status",
            headers={
                "Origin": origin,
                "Access-Control-Request-Method": "PATCH",
                "Access-Control-Request-Headers": "content-type",
            },
        )
        _check_status(
            ctx,
            f"CORS preflight PATCH from {origin.replace('http://', '')} -> 200",
            200,
            cors_code,
        )


def _login(ctx, session, account, password):
    session.jar.clear()
    code, _ = session.request(
        "POST",
        "/api/v1/iam/auth/login",
        json.dumps({"accountName": account, "password": password}),
    )
    _check_status(ctx, f"login {account}", 200, code)
    if session.has_auth_cookie():
        _pass(ctx, f"login {account} sets cookie")
    else:
        _fail(ctx, f"login {account} sets cookie", "no cookie in jar")


@pipe("verify.login")
def verify_login(ctx):
    sessions = _sessions(ctx)
    _login(ctx, sessions["admin"], "admin", "Admin@123")
    _login(ctx, sessions["manager"], "manager", "Manager@123")
    _login(ctx, sessions["operator"], "operator", "Operator@123")
    _login(ctx, sessions["user"], "user", "User@123")

    wrong = Session(ctx.settings["base_url"])
    code, _ = wrong.request(
        "POST",
        "/api/v1/iam/auth/login",
        json.dumps({"accountName": "admin", "password": "WrongPass@123"}),
    )
    _check_status(ctx, "login admin with wrong password -> 401", 401, code)


@pipe("verify.profile")
def verify_profile(ctx):
    sessions = _sessions(ctx)
    admin = sessions["admin"]

    code, body = admin.request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "admin GET /profile -> 200", 200, code)
    _check_json(ctx, "admin profile roles contains SUPER_ADMIN", body, _has_role_expr("SUPER_ADMIN"))
    _check_json(ctx, "admin profile permissions contains USER:READ", body, _has_perm_expr("USER:READ"))
    _check_json(ctx, "admin profile permissions contains ROLE:READ", body, _has_perm_expr("ROLE:READ"))
    _check_json(
        ctx,
        "admin profile permissions contains PERMISSION:READ",
        body,
        _has_perm_expr("PERMISSION:READ"),
    )
    _check_json(
        ctx,
        "admin profile shape (active/id/accountName/roles/permissions/lastLoginAt/createdAt/updatedAt)",
        body,
        'd.get("active") is True and d.get("id") and d.get("accountName") == "admin" '
        'and isinstance(d.get("roles"), list) and len(d.get("roles")) > 0 '
        'and isinstance(d.get("permissions"), list) and len(d.get("permissions")) > 0 '
        'and "lastLoginAt" in d and d.get("createdAt") is not None '
        'and d.get("updatedAt") is not None',
    )
    ctx.state["ADMIN_USER_ID"] = _jget(body, 'd.get("id")') or ""

    code, body = sessions["manager"].request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "manager GET /profile -> 200", 200, code)
    _check_json(ctx, "manager profile roles contains ADMIN", body, _has_role_expr("ADMIN"))

    code, body = sessions["operator"].request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "operator GET /profile -> 200", 200, code)
    _check_json(
        ctx, "operator profile roles contains OPERATIONS", body, _has_role_expr("OPERATIONS")
    )

    code, body = sessions["user"].request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "user GET /profile -> 200", 200, code)
    _check_json(ctx, "user profile roles contains USER", body, _has_role_expr("USER"))
    _check_json(
        ctx, "user profile permissions contains PROFILE:UPDATE", body, _has_perm_expr("PROFILE:UPDATE")
    )
    _check_json(
        ctx, "user profile permissions contains DASHBOARD:READ", body, _has_perm_expr("DASHBOARD:READ")
    )


@pipe("verify.rbac")
def verify_rbac(ctx):
    sessions = _sessions(ctx)
    admin = sessions["admin"]
    manager = sessions["manager"]
    operator = sessions["operator"]
    user = sessions["user"]

    code, _ = user.request("GET", "/api/v1/iam/users")
    _check_status(ctx, "user GET /users -> 403", 403, code)
    code, _ = user.request("GET", "/api/v1/iam/roles/all")
    _check_status(ctx, "user GET /roles/all -> 403", 403, code)
    code, _ = user.request("GET", "/api/v1/iam/permissions/all")
    _check_status(ctx, "user GET /permissions/all -> 403", 403, code)
    code, _ = operator.request("GET", "/api/v1/iam/users")
    _check_status(ctx, "operator GET /users -> 403", 403, code)
    code, _ = operator.request("GET", "/api/v1/iam/dashboard/summary")
    _check_status(ctx, "operator GET /dashboard/summary -> 200", 200, code)
    code, _ = manager.request("GET", "/api/v1/iam/users")
    _check_status(ctx, "manager GET /users -> 200", 200, code)
    code, _ = admin.request("GET", "/api/v1/iam/users")
    _check_status(ctx, "admin GET /users -> 200", 200, code)
    code, _ = manager.request("GET", "/api/v1/iam/roles/all")
    _check_status(ctx, "manager GET /roles/all -> 200", 200, code)
    code, _ = manager.request("GET", "/api/v1/iam/permissions/all")
    _check_status(ctx, "manager GET /permissions/all -> 200", 200, code)


@pipe("verify.dashboard")
def verify_dashboard(ctx):
    sessions = _sessions(ctx)
    code, body = sessions["admin"].request("GET", "/api/v1/iam/dashboard/summary")
    _check_status(ctx, "admin GET /dashboard/summary -> 200", 200, code)
    _check_json(ctx, "admin dashboard summary shape and seed counts", body, DASH_EXPR)

    code, body = sessions["user"].request("GET", "/api/v1/iam/dashboard/summary")
    _check_status(ctx, "user GET /dashboard/summary -> 200", 200, code)
    _check_json(ctx, "user dashboard summary shape and seed counts", body, DASH_EXPR)


@pipe("verify.users")
def verify_users(ctx):
    admin = _sessions(ctx)["admin"]

    code, body = admin.request(
        "GET",
        "/api/v1/iam/users?page=0&size=5&sortBy=accountName&sortDirection=ASC&keyword=nguyen",
    )
    _check_status(ctx, "admin GET /users keyword=nguyen page -> 200", 200, code)
    _check_json(
        ctx,
        "users search page shape",
        body,
        'isinstance(d.get("content"), list) and len(d["content"]) <= 5 '
        'and isinstance(d.get("totalElements"), int) and d.get("page") == 0 '
        'and d.get("size") == 5',
    )

    code, body = admin.request("GET", "/api/v1/iam/roles/all")
    _check_status(ctx, "admin GET /roles/all -> 200", 200, code)
    ctx.state["USER_ROLE_ID"] = _jget(
        body,
        'next((r.get("id") for r in d if isinstance(r, dict) '
        'and r.get("code") == "USER"), None)',
    ) or ""
    ctx.state["ADMIN_ROLE_ID"] = _jget(
        body,
        'next((r.get("id") for r in d if isinstance(r, dict) '
        'and r.get("code") == "ADMIN"), None)',
    ) or ""
    if ctx.state["USER_ROLE_ID"] and ctx.state["ADMIN_ROLE_ID"]:
        _pass(ctx, "captured USER/ADMIN role ids")
    else:
        _fail(
            ctx,
            "captured USER/ADMIN role ids",
            f"USER_ROLE_ID='{ctx.state['USER_ROLE_ID']}' "
            f"ADMIN_ROLE_ID='{ctx.state['ADMIN_ROLE_ID']}'",
        )

    code, body = admin.request("GET", "/api/v1/iam/users?keyword=admin&page=0&size=5")
    _check_status(ctx, "admin GET /users keyword=admin -> 200", 200, code)
    ctx.state["SEEDED_USER_ID"] = _jget(
        body,
        'next((u.get("id") for u in d.get("content", []) '
        'if u.get("accountName") == "admin"), '
        '(d.get("content") or [{}])[0].get("id") if d.get("content") else None)',
    ) or ""
    if ctx.state["SEEDED_USER_ID"]:
        code, body = admin.request(
            "GET", f"/api/v1/iam/users/{ctx.state['SEEDED_USER_ID']}"
        )
        _check_status(ctx, "admin GET /users/{seeded id} -> 200", 200, code)
        _check_json(
            ctx,
            "seeded user detail has roles array with code",
            body,
            'isinstance(d.get("roles"), list) and len(d["roles"]) > 0 '
            'and all(isinstance(r, dict) and r.get("code") for r in d["roles"])',
        )
    else:
        _fail(ctx, "captured seeded admin user id", "no id found in keyword=admin list")

    ctx.state["QA_USER_ID"] = ""
    if ctx.state["USER_ROLE_ID"]:
        code, body = admin.request(
            "POST",
            "/api/v1/iam/users",
            json.dumps({
                "accountName": "qa.tester",
                "password": "QaTester@123",
                "displayName": "QA Tester",
                "avatarUrl": "https://api.dicebear.com/9.x/initials/svg?seed=qa.tester",
                "roleIds": [ctx.state["USER_ROLE_ID"]],
                "active": True,
            }),
        )
        _check_status(ctx, "admin POST /users (qa.tester) -> 201", 201, code)
        ctx.state["QA_USER_ID"] = _jget(body, 'd.get("id")') or ""
    else:
        _fail(ctx, "admin POST /users (qa.tester)", "missing USER_ROLE_ID")

    code, _ = admin.request(
        "POST",
        "/api/v1/iam/users",
        json.dumps({
            "accountName": "qa.tester",
            "password": "QaTester@123",
            "displayName": "QA Tester",
            "avatarUrl": "https://api.dicebear.com/9.x/initials/svg?seed=qa.tester",
            "roleIds": [ctx.state["USER_ROLE_ID"]],
            "active": True,
        }),
    )
    _check_status(ctx, "admin POST duplicate /users -> 409", 409, code)

    qa_user_id = ctx.state["QA_USER_ID"]
    if qa_user_id:
        code, body = admin.request(
            "PUT",
            f"/api/v1/iam/users/{qa_user_id}",
            json.dumps({"displayName": "QA Tester Updated", "avatarUrl": "", "active": True}),
        )
        _check_status(ctx, "admin PUT /users/{id} -> 200", 200, code)
        _check_json(
            ctx, "updated user displayName", body, 'd.get("displayName") == "QA Tester Updated"'
        )

        code, body = admin.request("GET", f"/api/v1/iam/users/{qa_user_id}/roles")
        _check_status(ctx, "admin GET /users/{id}/roles -> 200", 200, code)
        if '"USER"' in body:
            _pass(ctx, "qa.tester roles contains USER")
        else:
            _fail(ctx, "qa.tester roles contains USER", "USER not present in response")

        if ctx.state["ADMIN_ROLE_ID"]:
            code, _ = admin.request(
                "POST",
                f"/api/v1/iam/users/{qa_user_id}/roles",
                json.dumps({"roleIds": [ctx.state["ADMIN_ROLE_ID"]]}),
            )
            _check_status(ctx, "admin POST /users/{id}/roles (ADMIN) -> 204", 204, code)
            code, _ = admin.request(
                "DELETE",
                f"/api/v1/iam/users/{qa_user_id}/roles",
                json.dumps({"roleIds": [ctx.state["ADMIN_ROLE_ID"]]}),
            )
            _check_status(ctx, "admin DELETE /users/{id}/roles (ADMIN) -> 204", 204, code)
        else:
            _fail(ctx, "admin assign/revoke role on qa.tester", "missing ADMIN_ROLE_ID")

        code, _ = admin.request(
            "PATCH",
            f"/api/v1/iam/users/{qa_user_id}/status",
            json.dumps({"active": False}),
        )
        _check_status(ctx, "admin PATCH /users/{id}/status active=false -> 204", 204, code)
        code, _ = admin.request(
            "PATCH",
            f"/api/v1/iam/users/{qa_user_id}/status",
            json.dumps({"active": True}),
        )
        _check_status(ctx, "admin PATCH /users/{id}/status active=true -> 204", 204, code)
    else:
        _fail(ctx, "qa.tester follow-up user flow", "no QA user id captured")

    admin_user_id = ctx.state.get("ADMIN_USER_ID", "")
    if admin_user_id:
        code, _ = admin.request("DELETE", f"/api/v1/iam/users/{admin_user_id}")
        _check_status(ctx, "guard: admin DELETE own id -> 422", 422, code)
        code, _ = admin.request(
            "PATCH",
            f"/api/v1/iam/users/{admin_user_id}/status",
            json.dumps({"active": False}),
        )
        _check_status(ctx, "guard: admin PATCH own status active=false -> 422", 422, code)
    else:
        _fail(ctx, "admin self-guards", "no admin user id captured")

    if qa_user_id:
        code, _ = admin.request("DELETE", f"/api/v1/iam/users/{qa_user_id}")
        _check_status(ctx, "admin DELETE /users/{id} -> 204", 204, code)


@pipe("verify.roles")
def verify_roles(ctx):
    admin = _sessions(ctx)["admin"]

    code, body = admin.request("GET", "/api/v1/iam/roles/all")
    _check_status(ctx, "admin GET /roles/all -> 200", 200, code)
    _check_json(
        ctx,
        "roles/all contains SUPER_ADMIN, ADMIN, OPERATIONS, USER",
        body,
        'isinstance(d, list) and {"SUPER_ADMIN","ADMIN","OPERATIONS","USER"}.issubset('
        '{r.get("code") for r in d if isinstance(r, dict)})',
    )

    code, body = admin.request(
        "POST",
        "/api/v1/iam/roles",
        json.dumps({"code": "QA_TEST", "description": "Temp QA role"}),
    )
    _check_status(ctx, "admin POST /roles -> 201", 201, code)
    ctx.state["QA_ROLE_ID"] = _jget(body, 'd.get("id")') or ""

    qa_role_id = ctx.state["QA_ROLE_ID"]
    if qa_role_id:
        code, body = admin.request(
            "PUT",
            f"/api/v1/iam/roles/{qa_role_id}",
            json.dumps({"code": "QA_TEST", "description": "Temp QA role updated"}),
        )
        _check_status(ctx, "admin PUT /roles/{id} -> 200", 200, code)
        _check_json(
            ctx, "updated role description", body, 'd.get("description") == "Temp QA role updated"'
        )

        code, body = admin.request("GET", "/api/v1/iam/permissions/all")
        _check_status(ctx, "admin GET /permissions/all -> 200", 200, code)
        _check_json(ctx, "permissions/all count >= 27", body, "isinstance(d, list) and len(d) >= 27")
        perm_id = _jget(
            body,
            'next((p.get("id") for p in d if isinstance(p, dict) and p.get("id")), None)',
        ) or ""

        if perm_id:
            code, _ = admin.request(
                "POST",
                f"/api/v1/iam/roles/{qa_role_id}/permissions",
                json.dumps({"permissionIds": [perm_id]}),
            )
            _check_status(ctx, "admin POST /roles/{id}/permissions -> 204", 204, code)

            code, body = admin.request("GET", f"/api/v1/iam/roles/{qa_role_id}")
            _check_status(ctx, "admin GET /roles/{id} -> 200", 200, code)
            if perm_id in body:
                _pass(ctx, "role detail permissions contains assigned permission id")
            else:
                _fail(
                    ctx,
                    "role detail permissions contains assigned permission id",
                    f"missing {perm_id}",
                )

            code, _ = admin.request(
                "DELETE",
                f"/api/v1/iam/roles/{qa_role_id}/permissions",
                json.dumps({"permissionIds": [perm_id]}),
            )
            _check_status(ctx, "admin DELETE /roles/{id}/permissions -> 204", 204, code)
        else:
            _fail(ctx, "capture permission id", "no permission id from /permissions/all")

        code, _ = admin.request("DELETE", f"/api/v1/iam/roles/{qa_role_id}")
        _check_status(ctx, "admin DELETE /roles/{id} -> 204", 204, code)
    else:
        _fail(ctx, "roles follow-up flow", "no role id captured")


@pipe("verify.permissions")
def verify_permissions(ctx):
    admin = _sessions(ctx)["admin"]

    code, body = admin.request("GET", "/api/v1/iam/permissions/all")
    _check_status(ctx, "admin GET /permissions/all -> 200", 200, code)
    _check_json(
        ctx,
        "permissions/all count >= 27 (re-check)",
        body,
        "isinstance(d, list) and len(d) >= 27",
    )

    code, body = admin.request(
        "POST",
        "/api/v1/iam/permissions",
        json.dumps({"resource": "QA", "action": "READ", "description": "qa"}),
    )
    _check_status(ctx, "admin POST /permissions -> 201", 201, code)
    qa_perm_id = _jget(body, 'd.get("id")') or ""

    if qa_perm_id:
        code, _ = admin.request(
            "PUT",
            f"/api/v1/iam/permissions/{qa_perm_id}",
            json.dumps({"resource": "QA", "action": "UPDATE", "description": "qa updated"}),
        )
        _check_status(ctx, "admin PUT /permissions/{id} -> 200", 200, code)
        code, _ = admin.request("DELETE", f"/api/v1/iam/permissions/{qa_perm_id}")
        _check_status(ctx, "admin DELETE /permissions/{id} -> 204", 204, code)
    else:
        _fail(ctx, "permissions follow-up flow", "no permission id captured")


@pipe("verify.logout")
def verify_logout(ctx):
    admin = _sessions(ctx)["admin"]
    code, _ = admin.request("POST", "/api/v1/iam/auth/logout")
    _check_status(ctx, "admin POST /auth/logout -> 200", 200, code)
    code, _ = admin.request("GET", "/api/v1/iam/profile")
    _check_status(ctx, "admin GET /profile after logout -> 401", 401, code)


@pipe("verify.summary")
def verify_summary(ctx):
    pass_count = ctx.state.get("verify_pass", 0)
    fail_count = ctx.state.get("verify_fail", 0)
    print("\n== Summary ==", flush=True)
    print(f"PASS: {pass_count}  FAIL: {fail_count}", flush=True)
    if fail_count > 0:
        raise RuntimeError(f"Verification failed: {fail_count} check(s)")
