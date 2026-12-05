package app.setmate.ui

internal actual fun isTouchDevice(): Boolean = js("!matchMedia('(pointer: fine)').matches")
