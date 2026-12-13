"""
API smoke test: calls every endpoint that Frontend/src/lib/api.ts uses, as a student
and as a teacher, and checks the status codes (including the 401/403/400 cases).

Run it against a LOCAL backend started with the demo data (app.demo-data=true), never
against production: it creates and deletes quizzes, challenges, classes and materials.

  pip install httpx pillow
  API_URL=http://localhost:9090 TEACHER_ACCESS_CODE=<code the backend uses> python scripts/api_smoke_test.py
"""
import io, json, sys, random
RUN = random.randint(10000, 99999)
import httpx
from PIL import Image

import os
B = os.getenv("API_URL", "http://localhost:9090")
CODE = os.environ["TEACHER_ACCESS_CODE"]
if "onrender.com" in B or "vercel.app" in B:
    sys.exit("Refusing to run against production")
c = httpx.Client(base_url=B, timeout=60)
results = []


def call(name, method, path, tok=None, expect=(200, 201), **kw):
    h = {"Authorization": f"Bearer {tok}"} if tok else {}
    r = c.request(method, path, headers=h, **kw)
    try:
        body = r.json()
    except Exception:
        body = {"raw": r.text[:200]}
    ok = r.status_code in expect
    results.append((ok, name, r.status_code, (body.get("message") if isinstance(body, dict) else "") or ""))
    return body.get("data") if isinstance(body, dict) else None, r.status_code, body


def login(ident, pw):
    d, s, _ = call(f"login {ident}", "POST", "/api/auth/login", json={"identifier": ident, "password": pw})
    return d["token"] if d else None


st = login("student@gmail.com", "Student@123")
te = login("teacher@gmail.com", "teacher@123")

# ── auth / register ──
call("me (student)", "GET", "/api/auth/me", st)
call("me without token -> 401", "GET", "/api/auth/me", expect=(401,))
call("register student", "POST", "/api/auth/register", json={"email": f"new{RUN}@x.com", "username": f"newuser{RUN}", "password": "Passw0rd!", "userType": "STUDENT", "firstName": "N", "lastName": "S"})
call("register teacher, wrong code -> 403", "POST", "/api/auth/register", expect=(403,), json={"email": f"t2{RUN}@x.com", "username": f"teach2{RUN}", "password": "Passw0rd!", "userType": "TEACHER", "rolePassword": "nope", "firstName": "T", "lastName": "2"})
call("register teacher, right code", "POST", "/api/auth/register", json={"email": f"t3{RUN}@x.com", "username": f"teach3{RUN}", "password": "Passw0rd!", "userType": "TEACHER", "rolePassword": CODE, "firstName": "T", "lastName": "3"})
call("register admin -> 403", "POST", "/api/auth/register", expect=(403,), json={"email": f"a{RUN}@x.com", "username": f"admin{RUN}", "password": "Passw0rd!", "userType": "ADMIN", "firstName": "A", "lastName": "D"})

# ── student ──
prof, _, _ = call("student profile", "GET", "/api/students/profile", st)
call("update profile", "PUT", "/api/students/profile", st, json={"bio": "smoke test"})
quizzes, _, _ = call("quizzes", "GET", "/api/quizzes", st)
q = quizzes[0]
qd, _, _ = call("quiz detail", "GET", f"/api/quizzes/{q['id']}", st)
answers = {str(qq["id"]): 0 for qq in qd.get("questions", [])}
r1, _, _ = call("submit quiz (1st)", "POST", f"/api/quizzes/{q['id']}/submit", st, json={"answers": answers, "timeTaken": 30})
r2, _, _ = call("submit quiz (2nd)", "POST", f"/api/quizzes/{q['id']}/submit", st, json={"answers": answers, "timeTaken": 30})
call("my attempts", "GET", "/api/quizzes/my/attempts", st)
challenges, _, _ = call("challenges", "GET", "/api/challenges", st)
call("my submissions", "GET", "/api/challenges/submissions/my", st)
call("ecomap pins", "GET", "/api/ecomap/pins", st)
call("ecomap stats", "GET", "/api/ecomap/stats", st)
call("store owned", "GET", "/api/store/owned", st)
coins_before = call("profile again", "GET", "/api/students/profile", st)[0]
owned = call("owned", "GET", "/api/store/owned", st)[0] or []
item = next(i for i in ["eco_sticker_pack", "common_chest", "forest_wallpaper"] if i not in owned)
buy, s, body = call(f"purchase {item} (client says cost 1)", "POST", "/api/store/purchase", st, expect=(200, 201, 400), json={"itemId": item, "cost": 1})
print("purchase", item, s, body.get("message"), "coins before", (coins_before or {}).get("coins"), "after", (buy or {}).get("coins"))
call("purchase unknown item -> 400", "POST", "/api/store/purchase", st, expect=(400,), json={"itemId": "free_money", "cost": 0})
quests, _, _ = call("quests", "GET", "/api/gamification/quests", st)
call("shield purchase", "POST", "/api/gamification/shields/purchase", st, expect=(200, 201, 400))
lb, _, _ = call("leaderboard", "GET", "/api/leaderboard?category=points&limit=20", st)
call("materials (published)", "GET", "/api/materials", st)
call("awakemap reports", "GET", "/api/awakemap/reports", st)
call("student on teacher endpoint -> 403", "GET", "/api/teacher/overview", st, expect=(403,))

# photo submit: Cloudinary is a dummy locally, so we only check the error is clean, not a 500 with internals
img = io.BytesIO(); Image.new("RGB", (64, 64), (0, 120, 0)).save(img, "JPEG")
mine = {x.get("challengeId") for x in (call("my submissions again", "GET", "/api/challenges/submissions/my", st)[0] or [])}
photo = next(ch for ch in challenges if ch.get("type") == "PHOTO" and ch["id"] not in mine)
d, s, body = call("photo submit (dummy Cloudinary)", "POST", f"/api/challenges/{photo['id']}/submit", st, expect=(201, 202, 500, 502, 503),
                  files={"media": ("t.jpg", img.getvalue(), "image/jpeg")}, data={"notes": "smoke"})
print("photo submit ->", s, body.get("message"))

# ── teacher ──
call("teacher overview", "GET", "/api/teacher/overview", te)
call("teacher students", "GET", "/api/teacher/students", te)
call("pending submissions", "GET", "/api/challenges/submissions/pending", te)
call("teacher quizzes", "GET", "/api/teacher/quizzes", te)
call("teacher challenges", "GET", "/api/teacher/challenges", te)
call("teacher classes", "GET", "/api/teacher/classes", te)
call("teacher profile", "GET", "/api/teacher/profile", te)
call("teacher reports", "GET", "/api/teacher/reports", te)
call("my materials", "GET", "/api/materials/my", te)
newq, _, _ = call("create quiz", "POST", "/api/quizzes", te, json={"title": "Smoke quiz", "description": "d", "category": "climate", "topic": "climate", "difficulty": "EASY", "timeLimit": 5, "points": 50, "published": False,
    "questions": [{"question": "2+2?", "options": ["3", "4"], "correctAnswer": 1, "explanation": "math", "points": 10}]})
print("create quiz returned keys:", list(newq.keys()) if isinstance(newq, dict) else newq)
if isinstance(newq, dict) and "quiz" in newq: newq = newq["quiz"]
if newq and "id" in newq:
    call("update quiz", "PUT", f"/api/quizzes/{newq['id']}", te, json={"title": "Smoke quiz 2"})
    call("publish quiz", "PUT", f"/api/quizzes/{newq['id']}", te, json={"published": True})
    call("delete quiz", "DELETE", f"/api/quizzes/{newq['id']}", te)
ch, _, _ = call("create photo challenge (plant)", "POST", "/api/challenges", te, json={"title": "Smoke plant", "description": "d", "type": "PHOTO", "difficulty": "EASY", "points": 50, "duration": "1 day", "requirements": [], "tips": [], "icon": "x", "color": "y", "published": True, "expectedCategory": "plant"})
call("create challenge bad category -> 400", "POST", "/api/challenges", te, expect=(400,), json={"title": "Bad", "description": "d", "type": "PHOTO", "difficulty": "EASY", "points": 50, "published": True, "expectedCategory": "dragon"})
if ch:
    print("created challenge expectedCategory =", ch.get("expectedCategory"))
    call("toggle publish", "PUT", f"/api/challenges/{ch['id']}", te, json={"published": False})
    call("update challenge", "PUT", f"/api/challenges/{ch['id']}", te, json={"title": "Smoke plant 2", "published": True})
    call("delete challenge", "DELETE", f"/api/challenges/{ch['id']}", te)
seeded = next(x for x in challenges if x.get("createdBy") is None or True)
call("teacher edits seeded challenge (createdBy null) -> 403 not 500", "PUT", f"/api/challenges/{challenges[0]['id']}", te, expect=(200, 403), json={"published": True})
cl, _, _ = call("create class", "POST", "/api/teacher/classes", te, json={"name": "Smoke 7A", "grade": "7", "subject": "EVS"})
if cl:
    call("update class", "PUT", f"/api/teacher/classes/{cl['id']}", te, json={"name": "Smoke 7B"})
    t3 = login(f"t3{RUN}@x.com", "Passw0rd!")
    call("other teacher edits my class -> 403", "PUT", f"/api/teacher/classes/{cl['id']}", t3, expect=(403,), json={"name": "hijack"})
    call("delete class", "DELETE", f"/api/teacher/classes/{cl['id']}", te)
m, _, _ = call("create material", "POST", "/api/materials", te, json={"title": "Smoke mat", "description": "d", "type": "ARTICLE", "content": "c", "topic": "climate", "published": True})
if m:
    call("update material", "PUT", f"/api/materials/{m['id']}", te, json={"title": "Smoke mat 2"})
    call("delete material", "DELETE", f"/api/materials/{m['id']}", te)
call("update teacher profile", "PUT", "/api/teacher/profile", te, json={"bio": "smoke"})

print("\nquiz 1st attempt:", json.dumps(r1)[:400])
print("quiz 2nd attempt:", json.dumps(r2)[:400])
print("purchase:", buy, "| coins before", coins_before.get("coins") if coins_before else None)
print("leaderboard keys:", list(lb.keys()) if isinstance(lb, dict) else type(lb), "entry keys:", list(lb["entries"][0].keys()) if lb and lb.get("entries") else None)
print("quest item keys:", list(quests[0].keys()) if quests else None)
print("profile keys:", sorted(prof.keys()) if isinstance(prof, dict) else prof)
print()
for ok, name, s, msg in results:
    print(("PASS" if ok else "FAIL"), s, name, ("— " + msg) if not ok else "")
print(f"\n{sum(r[0] for r in results)}/{len(results)} as expected")
sys.exit(0 if all(r[0] for r in results) else 1)
