package com.Lia.assistant.forge

object ForgeHtml {
    private const val SAFETY_NET_MARKER = "data-alya-safety-net"

    fun stripFences(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) {
            val firstNewline = s.indexOf('\n')
            if (firstNewline != -1) {
                s = s.substring(firstNewline + 1)
            }
        }
        if (s.endsWith("```")) {
            s = s.substring(0, s.length - 3)
        }
        return s.trim()
    }

    fun looksLikeHtml(s: String): Boolean {
        val lower = s.lowercase()
        return lower.contains("<html") || lower.contains("<!doctype html") ||
            (lower.contains("<body") && lower.contains("<head"))
    }

    fun repairTruncated(html: String): String {
        var out = html
        val lower = out.lowercase()
        if (lower.countOccurrences("<script") > lower.countOccurrences("</script>")) {
            out += "\n</script>"
        }
        if (lower.countOccurrences("<style") > lower.countOccurrences("</style>")) {
            out += "\n</style>"
        }
        if (!out.lowercase().contains("</body>")) {
            out += "\n</body>"
        }
        if (!out.lowercase().contains("</html>")) {
            out += "\n</html>"
        }
        return out
    }

    private fun String.countOccurrences(sub: String): Int {
        var idx = 0
        var count = 0
        while (true) {
            val next = indexOf(sub, idx)
            if (next < 0) break
            count++
            idx = next + sub.length
        }
        return count
    }

    fun withSafetyNet(html: String): String {
        if (html.contains(SAFETY_NET_MARKER)) return html
        val snippet = """
            <script $SAFETY_NET_MARKER="1">
            (function(){
              setTimeout(function(){
                var els = document.querySelectorAll('section,header,main,footer,article,div');
                var vh = window.innerHeight || 800;
                for (var i = 0; i < els.length; i++) {
                  var el = els[i];
                  if (el.getAttribute('aria-hidden') === 'true') continue;
                  var cs = getComputedStyle(el);
                  if (cs.position === 'fixed' || cs.pointerEvents === 'none') continue;
                  if (el.tagName === 'CANVAS') continue;
                  var r = el.getBoundingClientRect();
                  if (r.top < vh * 1.4 && parseFloat(cs.opacity) < 0.15) {
                    el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';
                    el.style.opacity = '1';
                    el.style.transform = 'none';
                  }
                }
              }, 1400);
            })();
            </script>
        """.trimIndent()
        val idx = html.lastIndexOf("</body>", ignoreCase = true)
        return if (idx >= 0) {
            html.substring(0, idx) + "\n" + snippet + "\n" + html.substring(idx)
        } else {
            html + "\n" + snippet
        }
    }
}
