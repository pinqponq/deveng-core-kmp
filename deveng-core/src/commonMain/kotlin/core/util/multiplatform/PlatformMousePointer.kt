package core.util.multiplatform

/** People on these platforms mostly use a mouse, so a swipe needs a visible button that does the same. */
fun Platform.isMousePointerHost(): Boolean =
    this == Platform.WEB || this == Platform.DESKTOP
