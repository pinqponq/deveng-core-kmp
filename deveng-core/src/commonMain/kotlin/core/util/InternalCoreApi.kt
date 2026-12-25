package core.util

@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "Shared between the deveng modules only. It can change or disappear without notice.",
)
@Retention(AnnotationRetention.BINARY)
annotation class InternalCoreApi
