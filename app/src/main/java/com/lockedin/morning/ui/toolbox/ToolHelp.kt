package com.lockedin.morning.ui.toolbox

/**
 * "How to use" steps for every tool, shown at the top of its page. Every tool in [Toolbox.ALL] needs an entry
 * (a unit test checks it). Write 2 to 5 short steps. Say what to tap, in the words on the screen.
 */
object ToolHelp {
    val STEPS by lazy {
        com.lockedin.morning.core.catalogRows("tools").associate { it.first() to it.drop(1) }
    }
}
