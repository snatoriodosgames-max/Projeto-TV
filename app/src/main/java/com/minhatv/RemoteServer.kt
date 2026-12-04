package com.minhatv

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors

class RemoteServer(
    private val port: Int,
    private val pin: String,
    private val onKey: (String) -> Unit,
    private val onText: (String) -> Unit
) {
    @Volatile private var running = false
    @Volatile private var failures = 0
    private var server: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool()

    fun start() {
        if (running) return
        running = true
        Thread {
            try {
                val ss = ServerSocket(port)
                server = ss
                while (running) {
                    val s = ss.accept()
                    pool.execute { handle(s) }
                }
            } catch (_: Exception) {
                running = false
            }
        }.start()
    }

    fun stop() {
        running = false
        try { server?.close() } catch (_: Exception) {}
        pool.shutdownNow()
    }

    private fun handle(s: Socket) {
        try {
            s.soTimeout = 4000
            val input = s.getInputStream().bufferedReader(Charsets.UTF_8)
            val line = input.readLine() ?: return
            while (true) {
                val h = input.readLine() ?: break
                if (h.isEmpty()) break
            }
            val parts = line.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                reply(s, 405, "text/plain", "x")
                return
            }
            val target = parts[1]
            val path = target.substringBefore("?")
            val query = parseQuery(target.substringAfter("?", ""))

            val given = query["pin"] ?: ""
            val ok = failures < 30 && MessageDigest.isEqual(given.toByteArray(), pin.toByteArray())
            if (!ok) {
                if (given.isNotEmpty()) failures++
                reply(s, 403, "text/plain; charset=utf-8", "PIN invalido")
                return
            }

            when (path) {
                "/" -> reply(s, 200, "text/html; charset=utf-8", PAGE)
                "/k" -> {
                    query["key"]?.let { onKey(it) }
                    reply(s, 200, "text/plain", "ok")
                }
                "/t" -> {
                    query["text"]?.let { onText(it) }
                    reply(s, 200, "text/plain", "ok")
                }
                else -> reply(s, 404, "text/plain", "nao encontrado")
            }
        } catch (_: Exception) {
        } finally {
            try { s.close() } catch (_: Exception) {}
        }
    }

    private fun parseQuery(q: String): Map<String, String> {
        val m = HashMap<String, String>()
        q.split("&").forEach {
            if (it.isNotEmpty()) {
                val k = URLDecoder.decode(it.substringBefore("="), "UTF-8")
                val v = URLDecoder.decode(it.substringAfter("=", ""), "UTF-8")
                m[k] = v
            }
        }
        return m
    }

    private fun reply(s: Socket, code: Int, type: String, body: String) {
        val b = body.toByteArray(Charsets.UTF_8)
        val status = when (code) {
            200 -> "OK"
            403 -> "Forbidden"
            404 -> "Not Found"
            else -> "Error"
        }
        val head = "HTTP/1.1 " + code + " " + status +
            "\r\nContent-Type: " + type +
            "\r\nContent-Length: " + b.size +
            "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
        val out = s.getOutputStream()
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(b)
        out.flush()
    }

    companion object {
        const val PORT = 4011

        fun newPin(): String = String.format("%06d", SecureRandom().nextInt(1000000))

        fun localIp(): String? {
            return try {
                val addrs = NetworkInterface.getNetworkInterfaces().toList()
                    .filter { it.isUp && !it.isLoopback }
                    .flatMap { ni ->
                        ni.inetAddresses.toList()
                            .filter { it is Inet4Address && it.isSiteLocalAddress }
                            .map { Pair(ni.name, it.hostAddress) }
                    }
                (addrs.firstOrNull { it.first.startsWith("wlan") } ?: addrs.firstOrNull())?.second
            } catch (_: Exception) {
                null
            }
        }

        private val PAGE = """
<!DOCTYPE html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>MinhaTV</title><style>
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;background:#0b0f19;color:#fff;font-family:system-ui,sans-serif;display:flex;flex-direction:column;align-items:center;padding:20px;touch-action:manipulation;user-select:none}
h1{font-size:18px;margin:0 0 16px;color:#60a5fa}
.pad{display:grid;grid-template-columns:repeat(3,84px);grid-template-rows:repeat(3,84px);gap:10px;margin:8px 0 20px}
button{background:#1e293b;color:#fff;border:0;border-radius:18px;font-size:26px}
button:active{background:#38bdf8;color:#000}
.ok{background:#38bdf8;color:#000;font-weight:700;font-size:20px}
.row{display:flex;gap:12px;margin-bottom:20px}
.row button{width:104px;height:56px;font-size:16px}
form{display:flex;gap:8px;width:100%;max-width:340px}
input{flex:1;padding:12px;border-radius:12px;border:0;font-size:16px}
form button{padding:0 16px;font-size:15px}
#s{margin-top:14px;font-size:12px;color:#94a3b8}
</style></head><body>
<h1>MinhaTV</h1>
<div class="pad">
<span></span><button data-k="UP">&#9650;</button><span></span>
<button data-k="LEFT">&#9664;</button><button class="ok" data-k="OK">OK</button><button data-k="RIGHT">&#9654;</button>
<span></span><button data-k="DOWN">&#9660;</button><span></span>
</div>
<div class="row"><button data-k="BACK">Voltar</button><button data-k="HOME">In&iacute;cio</button></div>
<form id="f"><input id="t" placeholder="Buscar app..." autocomplete="off"><button>Buscar</button></form>
<div id="s"></div>
<script>
var pin=new URLSearchParams(location.search).get('pin')||'';
function send(path,params){
  params.pin=pin;
  var q=Object.keys(params).map(function(k){return k+'='+encodeURIComponent(params[k])}).join('&');
  return fetch(path+'?'+q).then(function(r){document.getElementById('s').textContent=r.ok?'':'PIN invalido';}).catch(function(){document.getElementById('s').textContent='Sem conexao';});
}
document.querySelectorAll('button[data-k]').forEach(function(b){
  var tm=null,iv=null,k=b.getAttribute('data-k');
  var rep=(k==='UP'||k==='DOWN'||k==='LEFT'||k==='RIGHT');
  function stop(){clearTimeout(tm);clearInterval(iv);}
  b.addEventListener('pointerdown',function(e){
    e.preventDefault();
    if(navigator.vibrate)navigator.vibrate(8);
    send('/k',{key:k});
    if(rep){tm=setTimeout(function(){iv=setInterval(function(){send('/k',{key:k});},140);},350);}
  });
  ['pointerup','pointerleave','pointercancel'].forEach(function(ev){b.addEventListener(ev,stop);});
});
document.getElementById('f').addEventListener('submit',function(e){
  e.preventDefault();
  var t=document.getElementById('t');
  send('/t',{text:t.value});
  t.blur();
});
</script></body></html>
"""
    }
}
