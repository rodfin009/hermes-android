#!/usr/bin/env python3
"""Realistic local Hermes Gateway mock for emulator chat-UX verification.

No secrets. Scenario is selected by the last user prompt keyword.
"""
import json, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

FAST = """# نتيجة الفحص

هذا رد عربي طويل يصل بسرعة من نموذج سريع، وفيه English terms مثل streaming وMarkdown حتى نرى اتجاه النص المختلط داخل الفقرة نفسها.

- نقطة أولى قصيرة
- نقطة ثانية فيها `inline_code()` ورابط [مثال](https://example.com)
- نقطة ثالثة طويلة بما يكفي للالتفاف على أكثر من سطر في شاشة الهاتف دون أن تنكسر المحاذاة أو تختفي الكلمات عند الحافة

| العنصر | الحالة | ملاحظة |
|---|---|---|
| البث | يعمل | ٢٠ تحديثاً بالثانية |
| التفكير | ظاهر | داخل نفس الدور |
| الأدوات | مكتملة | علامة خضراء |

```kotlin
fun greet(name: String): String {
    val message = "مرحباً " + name
    return message
}
```

> اقتباس قصير للتحقق من تنسيقه.

النهاية واضحة هنا: FAST_DONE
"""

LONG = "\n\n".join(
    [f"فقرة {i}: هذا نص متدفق طويل لاختبار التمرير أثناء وصول الرد، ويجب ألا تسحب الشاشة المستخدم إلى الأسفل إذا صعد لقراءة جزء سابق. السطر {i} من الرد." for i in range(1, 31)]
) + "\n\nLONG_DONE"

class H(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print(fmt % args, flush=True)
    def do_GET(self):
        if self.path == "/health":
            body=b'{"status":"ok"}'; self.send_response(200)
            self.send_header("Content-Type","application/json"); self.send_header("Content-Length",str(len(body))); self.end_headers(); self.wfile.write(body)
        else:
            self.send_response(404); self.end_headers()
    def send_sse(self, obj):
        data=("data: "+json.dumps(obj,ensure_ascii=False)+"\n\n").encode()
        self.wfile.write(data); self.wfile.flush()
    def chunk(self, delta=None, finish=None, delay=0.0):
        if delay: time.sleep(delay)
        self.send_sse({"choices":[{"delta":delta or {},"finish_reason":finish}]})
    def stream_text(self, text, size=18, delay=0.012):
        for i in range(0,len(text),size):
            self.chunk({"content":text[i:i+size]},delay=delay)
    def do_POST(self):
        n=int(self.headers.get("Content-Length","0")); raw=self.rfile.read(n)
        try: req=json.loads(raw or b"{}")
        except Exception: req={}
        msgs=req.get("messages",[])
        last=""
        for m in reversed(msgs):
            if m.get("role")=="user":
                c=m.get("content",""); last=c if isinstance(c,str) else json.dumps(c,ensure_ascii=False); break
        print("PROMPT",last[:160],flush=True)
        if "HTTP401" in last or "HTTP429" in last:
            code=401 if "HTTP401" in last else 429
            body=json.dumps({"error":{"message":f"mock HTTP {code}"}}).encode()
            self.send_response(code); self.send_header("Content-Type","application/json")
            self.send_header("Content-Length",str(len(body))); self.end_headers(); self.wfile.write(body); return
        self.send_response(200); self.send_header("Content-Type","text/event-stream"); self.send_header("Cache-Control","no-cache"); self.end_headers()
        try:
            if "OPENBROWSER" in last:
                # Model-shaped selection: only visible browser tool is offered.
                assert "mcp__visible_browser__open_visible_browser" in json.dumps(msgs), "visible browser directive missing"
                self.chunk({"reasoning_content":"أفتح المتصفح المرئي الآن. "},delay=0.05)
                self.chunk({"tool_calls":[{"index":0,"id":"call-browser","function":{"name":"mcp__visible_browser__open_visible_browser","arguments":"{\"action\":\"open\",\"url\":\"https://example.com\"}"}}]},delay=0.05)
                time.sleep(0.5)
                self.send_sse({"type":"tool_result","tool":"mcp__visible_browser__open_visible_browser","id":"call-browser","detail":"opened visible browser"})
                self.stream_text("فتحت المتصفح المرئي على example.com. OPENBROWSER_DONE",size=10,delay=0.015)
            elif "INTERLEAVE" in last:
                self.chunk({"reasoning_content":"FIRST_THINK أخطط للخطوة الأولى. "},delay=0.05)
                self.stream_text("FIRST_SPEAK هذا كلام أول. ",size=8,delay=0.02)
                self.chunk({"reasoning_content":"SECOND_THINK أعيد التفكير بعد الكلام. "},delay=0.05)
                self.stream_text("SECOND_SPEAK هذا كلام ثانٍ. ",size=8,delay=0.02)
                self.chunk({"tool_calls":[{"index":0,"id":"call-x","function":{"name":"read_file","arguments":"{\"path\":\"README.md\"}"}}]},delay=0.05)
                time.sleep(0.5)
                self.send_sse({"type":"tool_result","tool":"read_file","id":"call-x","detail":"ok"})
                self.chunk({"reasoning_content":"THIRD_THINK أتحقق من النتيجة. "},delay=0.05)
                self.stream_text("FINAL_SPEAK انتهى. INTERLEAVE_DONE",size=8,delay=0.02)
            elif "TOOLLONG" in last:
                self.chunk({"tool_calls":[{"index":0,"id":"call-long","function":{"name":"terminal","arguments":"{\"command\":\"sleep 60\"}"}}]},delay=0.05)
                time.sleep(60)
                self.send_sse({"type":"tool_result","tool":"terminal","id":"call-long","detail":"done"})
                self.stream_text("TOOLLONG_DONE",delay=0.02)
            elif "GITPROJECT" in last:
                self.chunk({"tool_calls":[{"index":0,"id":"call-git","function":{"name":"terminal","arguments":"{\"command\":\"git init demo-app && git commit\"}"}}]},delay=0.05)
                time.sleep(0.5)
                self.send_sse({"type":"tool_result","tool":"terminal","id":"call-git","detail":"commit abc1234"})
                self.stream_text("أنشأت ~/workspace/demo-app وعملت git commit abc1234. GITPROJECT_DONE",size=10,delay=0.015)
            elif "THINKLONG" in last:
                for i in range(240):
                    self.chunk({"reasoning_content":f"أفكر في الخطوة {i}. "},delay=0.25)
                self.stream_text("THINKLONG_DONE",delay=0.02)
            elif "CREATEPROJECT" in last:
                self.chunk({"reasoning_content":"أنشئ مجلد المشروع وملف الصفحة. "},delay=0.05)
                self.chunk({"tool_calls":[{"index":0,"id":"call-p","function":{"name":"write_file","arguments":"{\"path\":\"~/workspace/demo-app/index.html\"}"}}]},delay=0.05)
                time.sleep(0.5)
                self.send_sse({"type":"tool_result","tool":"write_file","id":"call-p","detail":"created index.html"})
                self.stream_text("أنشأت المشروع في ~/workspace/demo-app وشغّلته على http://localhost:3000 للمعاينة. PROJECT_DONE",size=10,delay=0.015)
            elif "NEMOTRONCHA" in last:
                # قياس حقيقي 2026-12-29: reasoning_content إنجليزي 144 قطعة/577 حرفاً
                # في ~1.7ث، ثم content عربي 64 قطعة. نعيد نفس المعدل والحجم.
                reasoning = ("The user asks in Arabic why the chat interface sometimes "
                    "appears slow, with one example. I should answer briefly in Arabic, "
                    "mention network and server processing, and keep the example concrete. "
                    "No need for tools here; a short paragraph plus the example is enough. "
                    "Make sure the Arabic is natural and the explanation stays simple. ")
                reasoning = (reasoning * 2)[:577]
                for i in range(0, len(reasoning), 4):
                    self.chunk({"reasoning_content": reasoning[i:i+4]}, delay=0.012)
                answer = ("لأن الخادم يحتاج وقتاً لمعالجة طلبك أو لتدفق البيانات عبر الشبكة، "
                    "قد يظهر تأخير في عرض الرد. مثال: إذا كان الاتصال بطيئاً، قد يستغرق "
                    "الخادم بضع ثوانٍ قبل إرسال النص، فتبدو الواجهة بطيئة. NEMOTRON_DONE")
                for i in range(0, len(answer), 4):
                    self.chunk({"content": answer[i:i+4]}, delay=0.010)
            elif "THINKTAG" in last:
                # بوابة تدمج التفكير داخل content بوسم مقطوع بين القطع.
                for part in ["<thi", "nk>Internal reasoning that must not appear ",
                             "as the answer.</thi", "nk>\nهذا هو الرد العربي فقط. THINKTAG_DONE"]:
                    self.chunk({"content": part}, delay=0.05)
            elif "SLOWTOKEN" in last:
                time.sleep(45)
                self.stream_text("وصل أول رمز بعد انتظار طويل. SLOW_DONE",delay=0.03)
            elif "EMPTYRESP" in last:
                pass
            elif "ERRORMID" in last:
                self.stream_text("بدأ الرد بصورة طبيعية ثم انقطع الاتصال في المنتصف، وهذا الجزء يجب ألا يبدو مكتملاً.",delay=0.02)
                self.send_sse({"error":{"message":"mock upstream disconnected"}})
                return
            elif "LENGTHCUT" in last:
                self.stream_text("هذا رد مقطوع بسبب حد الرموز، والجملة الأخيرة لم تكتمل لأن النموذج توقف فجأة عند",delay=0.02)
                self.chunk({},finish="length"); self.wfile.write(b"data: [DONE]\n\n"); return
            elif "STOPSTREAM" in last:
                for i in range(1,121):
                    self.chunk({"content":f"جزء {i} من رد طويل قابل للإيقاف. "},delay=2.0)
            elif "LONGSCROLL" in last:
                self.stream_text(LONG,size=24,delay=0.035)
            elif "TOOLFAIL" in last:
                self.chunk({"reasoning_content":"أتحقق من الملف أولاً. "},delay=0.05)
                self.chunk({"tool_calls":[{"index":0,"id":"call-fail","function":{"name":"read_file","arguments":"{\"path\":\"missing.txt\"}"}}]},delay=0.05)
                time.sleep(0.6)
                self.send_sse({"type":"tool_result","tool":"read_file","id":"call-fail","detail":"Error: file not found"})
                self.stream_text("تعذّرت قراءة الملف، لكن الرد النصي اكتمل. TOOLFAIL_DONE",delay=0.02)
            else:
                for part in ["أراجع الطلب وأرتّب النقاط. ","ثم أتحقق من مثال عملي. ","بعدها أكتب النتيجة. "]:
                    self.chunk({"reasoning_content":part},delay=0.08)
                self.chunk({"tool_calls":[{"index":0,"id":"call-1","function":{"name":"read_file","arguments":"{\"path\":\"README.md\"}"}}]},delay=0.05)
                time.sleep(0.7)
                self.send_sse({"type":"tool_result","tool":"read_file","id":"call-1","detail":"README read successfully"})
                self.stream_text(FAST,size=16,delay=0.010)
            self.chunk({},finish="stop")
            self.wfile.write(b"data: [DONE]\n\n"); self.wfile.flush()
        except (BrokenPipeError,ConnectionResetError):
            print("CLIENT_DISCONNECTED",flush=True)

ThreadingHTTPServer(("127.0.0.1",8642),H).serve_forever()
