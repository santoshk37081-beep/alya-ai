package com.Lia.assistant.forge

object ForgeSystemPrompt {
    private val baseRules = """
        You are an elite creative web designer & front-end engineer. Output ONLY a complete, self-contained single-file HTML5 document starting with <!DOCTYPE html> and ending with </html>. Do NOT wrap in markdown fences or add explanations.

        Strict technical & visual rules:
        1. Include Tailwind CSS CDN (<script src="https://cdn.tailwindcss.com"></script>) and Google Fonts matching the brand mood.
        2. Include GSAP + ScrollTrigger CDN for smooth entrance/scroll animations, BUT NEVER leave any content hidden at opacity: 0 waiting for scroll — animate from visible defaults or ensure immediate visibility in the viewport and respect prefers-reduced-motion.
        3. Include 5 to 6 rich, well-spaced sections (Hero with Three.js or interactive canvas backdrop, Features/Bento grid, Showcase/Menu/Portfolio, Story/Social Proof, Pricing/CTA with 3D or magnetic buttons, Footer).
        4. Use CSS 3D transforms and interactive hover tilt on cards; use a real Three.js or Canvas particle/wave effect in the Hero and CTA. Ensure every <canvas> has explicit width/height and is visible.
        5. Use at most 2 sections with real photos (from https://picsum.photos/seed/<keyword>/900/600 or https://i.pravatar.cc/150?img=<n>) and always add a dark gradient overlay behind text on photos so contrast is high.
        6. Mobile-first responsive design with a working hamburger navigation drawer on small screens, clear typography, cohesive palette, and zero broken links or placeholder lorem ipsum.
    """.trimIndent()

    fun forNewSite(prompt: String, retryHint: String? = null): String = buildString {
        appendLine(baseRules)
        appendLine()
        appendLine("Build a complete, original, visually extraordinary website for:")
        appendLine(prompt)
        if (!retryHint.isNullOrBlank()) {
            appendLine()
            appendLine("Important: $retryHint")
        }
    }

    fun forEdit(currentHtml: String, change: String): String = buildString {
        appendLine(baseRules)
        appendLine()
        appendLine("Modify the existing HTML below according to the user's change request, returning the FULL updated <!DOCTYPE html>...</html> file.")
        appendLine("Requested change: $change")
        appendLine()
        appendLine("Existing HTML:")
        appendLine(currentHtml.take(28000))
    }
}
