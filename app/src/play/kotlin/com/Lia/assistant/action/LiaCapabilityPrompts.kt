package com.Lia.assistant.action

object LiaCapabilityPrompts {
    fun toolInstruction(name: String): String =
        "You can open apps (open_app), call contacts (call_contact), open message composers (message_contact where the user taps Send), and build websites (build_website). You are also great at coding, debugging, and explaining code step by step—never refuse coding questions."
}
