package core.platerecognition.manager

import core.platerecognition.engine.PlateRecognitionEngines
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val CLOSED_MESSAGE = "PlateRecognitionModelManager is already closed."

/**
 * Loads the detector and OCR models in the background and keeps them loaded between camera screens.
 *
 * The app owns the manager and closes it, for example in `ViewModel.onCleared`.
 */
class PlateRecognitionModelManager internal constructor(
    dispatcher: CoroutineDispatcher,
    private val openEngines: (PlateRecognitionModelSpec) -> PlateRecognitionEngines,
) : AutoCloseable {
    private val lifecycleLock = Any()
    private val preparationScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _state = MutableStateFlow<PlateRecognitionPreparationState>(PlateRecognitionPreparationState.Idle)
    private var preparation: PlateRecognitionModelPreparation? = null
    private var preparedEngines: PlateRecognitionEngines? = null
    private var openSessionCount = 0

    val state: StateFlow<PlateRecognitionPreparationState> = _state.asStateFlow()

    constructor() : this(
        dispatcher = Dispatchers.Default.limitedParallelism(1),
        openEngines = { spec ->
            PlateRecognitionEngines.open(
                detectorModelFile = spec.detectorModelFile,
                ocrModelFile = spec.ocrModelFile,
                config = spec.config,
            )
        },
    )

    /**
     * Starts loading the models of [spec] and returns immediately.
     *
     * A call with the [spec] that is loading or ready changes nothing. Another [spec] replaces the
     * loaded models, which needs every plate recognition handle of this manager to be closed.
     *
     * @throws IllegalStateException when the manager is closed, when another [spec] is still loading
     * or when a plate recognition handle still uses the loaded models.
     */
    fun prepareModels(spec: PlateRecognitionModelSpec) {
        synchronized(lifecycleLock) {
            checkNotClosed()
            val isLoading = isPreparing()
            val isSameSpec = preparation?.spec == spec
            if (isSameSpec && (isLoading || _state.value is PlateRecognitionPreparationState.Ready)) return

            check(!isLoading) { "Other plate recognition models are still loading." }
            check(openSessionCount == 0) { "Close the plate recognition handles before loading other models." }

            val nextPreparation = PlateRecognitionModelPreparation(spec = spec, completion = CompletableDeferred())
            preparation = nextPreparation
            _state.value = PlateRecognitionPreparationState.Loading
            preparationScope.launch { executePreparation(nextPreparation) }
        }
    }

    /** Returns true if the models for the given [spec] are prepared and ready for use. */
    fun isModelsReady(spec: PlateRecognitionModelSpec): Boolean = synchronized(lifecycleLock) {
        preparation?.spec == spec && _state.value is PlateRecognitionPreparationState.Ready
    }

    /**
     * Waits until the models are ready.
     *
     * @throws IllegalStateException when no preparation was requested or the manager is closed.
     * A failed preparation throws its own error.
     */
    suspend fun waitUntilReady() {
        val completion = synchronized(lifecycleLock) {
            checkNotClosed()
            checkNotNull(preparation) { "No plate recognition model preparation was requested." }.completion
        }

        completion.await()
    }

    /**
     * Cancels a running preparation and releases the models. A handle that is still open stops
     * producing results. Every call waits for an inference that is already running, also when another
     * thread is closing the manager at the same time.
     */
    override fun close() {
        val closedPreparation: PlateRecognitionModelPreparation?
        val closedEngines: PlateRecognitionEngines?
        synchronized(lifecycleLock) {
            closedPreparation = preparation
            closedEngines = preparedEngines
            preparation = null
            _state.value = PlateRecognitionPreparationState.Closed
        }

        closedPreparation?.completion?.completeExceptionally(IllegalStateException(CLOSED_MESSAGE))
        preparationScope.cancel()
        closedEngines?.close()
    }

    /** Lets one analyzer use the models until it closes the returned session. */
    internal fun openSession(): PlateRecognitionModelSession = synchronized(lifecycleLock) {
        checkNotClosed()
        val engines = preparedEngines
        check(engines != null && _state.value is PlateRecognitionPreparationState.Ready) {
            "Plate recognition models are not ready."
        }

        openSessionCount++
        PlateRecognitionModelSession(
            engines = engines,
            preparedConfig = checkNotNull(preparation).spec.config,
            onRelease = ::releaseSession,
        )
    }

    private fun releaseSession() {
        synchronized(lifecycleLock) { openSessionCount-- }
    }

    private fun executePreparation(currentPreparation: PlateRecognitionModelPreparation) {
        try {
            takePreparedEngines()?.close()
            val engines = openEngines(currentPreparation.spec)
            if (!storeEngines(currentPreparation = currentPreparation, engines = engines)) {
                engines.close()
                return
            }

            engines.warmUp()
            finishPreparation(currentPreparation)
        } catch (error: Throwable) {
            failPreparation(currentPreparation = currentPreparation, error = error)
        }
    }

    /** The old models are released before the new ones load, so that both are never in memory together. */
    private fun takePreparedEngines(): PlateRecognitionEngines? = synchronized(lifecycleLock) {
        preparedEngines.also { preparedEngines = null }
    }

    /** The manager owns the engines from here on, so that [close] waits for their warm-up. */
    private fun storeEngines(
        currentPreparation: PlateRecognitionModelPreparation,
        engines: PlateRecognitionEngines,
    ): Boolean = synchronized(lifecycleLock) {
        if (preparation !== currentPreparation) return false

        preparedEngines = engines
        changeState(currentPreparation = currentPreparation, state = PlateRecognitionPreparationState.Warming)
    }

    private fun finishPreparation(currentPreparation: PlateRecognitionModelPreparation) {
        if (changeState(currentPreparation = currentPreparation, state = PlateRecognitionPreparationState.Ready)) {
            currentPreparation.completion.complete(Unit)
        }
    }

    private fun failPreparation(currentPreparation: PlateRecognitionModelPreparation, error: Throwable) {
        takePreparedEngines()?.close()
        changeState(currentPreparation = currentPreparation, state = PlateRecognitionPreparationState.Failed(error))
        currentPreparation.completion.completeExceptionally(error)
    }

    /** Returns false when the manager was closed after [currentPreparation] started. */
    private fun changeState(
        currentPreparation: PlateRecognitionModelPreparation,
        state: PlateRecognitionPreparationState,
    ): Boolean = synchronized(lifecycleLock) {
        val isCurrent = preparation === currentPreparation
        if (isCurrent) _state.value = state
        isCurrent
    }

    private fun isPreparing(): Boolean =
        _state.value is PlateRecognitionPreparationState.Loading || _state.value is PlateRecognitionPreparationState.Warming

    private fun isClosed(): Boolean = _state.value is PlateRecognitionPreparationState.Closed

    private fun checkNotClosed() {
        check(!isClosed()) { CLOSED_MESSAGE }
    }
}
