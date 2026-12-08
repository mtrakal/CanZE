package lu.fisch.canze.domain.dtc

/** An ECU that can be asked for its diagnostic trouble codes. */
data class DiagnosticEcu(val mnemonic: String, val name: String, val renaultId: Int)

/** A diagnostic trouble code an ECU reported. */
data class Dtc(
    /** The raw code: 2 bytes DTC and 1 byte test, hex (e.g. "c11787"). */
    val code: String,
    /** The code as shown to people (e.g. "U01187"). */
    val displayCode: String,
    val description: String,
    /** Status flags (ISO 14229 status byte). */
    val flags: Int,
    val flagDescription: String,
)

/** Something that went wrong without ending the query; in the order it happened. */
sealed interface DtcProblem {
    /** The ECU has no definition files: the default definitions are used. */
    data object NoEcuDefinitions : DtcProblem

    /** The ECU has no field to start a diagnostic session. */
    data object NoSessionField : DtcProblem

    /** The diagnostic session did not start: the answer or the error. */
    data class SessionNotStarted(val detail: String) : DtcProblem

    /** The ECU has no field for this DTC request. */
    data class NoRequestField(val request: String) : DtcProblem

    /** The ECU answered this DTC request with something else, or not at all (error text). */
    data class UnexpectedAnswer(val request: String, val answer: String) : DtcProblem

    /** A DTC block that could not be decoded. */
    data class Uninterpretable(val raw: String, val reason: String) : DtcProblem
}

/** Why reading or clearing stopped. */
sealed interface DtcFailure {
    data object UnknownEcu : DtcFailure
    data object NoConnection : DtcFailure

    /** The dongle or the diagnostic session could not be initialised. */
    data object InitFailed : DtcFailure

    /** The ECU has no field to clear its DTCs. */
    data object NoClearField : DtcFailure

    /** The clear request got no answer: the error text. */
    data class RequestFailed(val error: String) : DtcFailure

    /** The clear request got another answer than the positive response. */
    data class UnexpectedAnswer(val answer: String) : DtcFailure
}

sealed interface DtcReadResult {
    val problems: List<DtcProblem>

    /** [dtcs] are the active codes (codes never tested are left out). */
    data class Read(val dtcs: List<Dtc>, override val problems: List<DtcProblem>) : DtcReadResult

    data class Failed(val reason: DtcFailure, override val problems: List<DtcProblem>) : DtcReadResult
}

sealed interface DtcClearResult {
    val problems: List<DtcProblem>

    data class Cleared(override val problems: List<DtcProblem>) : DtcClearResult

    data class Failed(val reason: DtcFailure, override val problems: List<DtcProblem>) : DtcClearResult
}

/** The steps of [DtcRepository.read] / [DtcRepository.clear] in the order they happen. */
sealed interface DtcProgress {
    /** The ECU's definitions are loaded (or not, then a [Problem] came first); the dongle is initialised next. */
    data object Initialising : DtcProgress

    /** The ECU needs a diagnostic session: starting it. */
    data object SessionStarting : DtcProgress

    /** Sending one DTC request (response id, e.g. "5902ff"). */
    data class Requesting(val request: String) : DtcProgress

    /** An active DTC in the answer. */
    data class Found(val dtc: Dtc) : DtcProgress

    /** A problem, also listed in the result. */
    data class Problem(val problem: DtcProblem) : DtcProgress
}
