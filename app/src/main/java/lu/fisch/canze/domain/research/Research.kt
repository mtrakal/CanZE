package lu.fisch.canze.domain.research

import lu.fisch.canze.CanZeApplication

/** A field of the user's `_Research.csv`. */
data class ResearchField(
    val sid: String,
    /** "name (unit)", as the research screen labels it. */
    val label: String,
    /** Decimals of the shown value. */
    val decimals: Int,
    /** A text field (shown as it is). */
    val isString: Boolean,
)

/** The outcome of loading `_Research.csv`. */
sealed interface ResearchLoad {
    data class Loaded(val fields: List<ResearchField>) : ResearchLoad

    /** The file is missing or could not be loaded; [message] is the toast of `ResearchActivity`. */
    data class Failed(val message: String) : ResearchLoad
}

/** The research definitions: the user's field file in place of the car's fields, and the field log. */
interface ResearchDefinitions {
    /** Loads the frames again and the fields of `_Research.csv` from the CanZE folder. */
    fun load(): ResearchLoad

    /** Loads the car's frames and fields again. */
    fun restore()

    /** Every received field value is logged (`CanZeApplication.container.appState.fieldLogMode`). */
    var fieldLogMode: Boolean
}
