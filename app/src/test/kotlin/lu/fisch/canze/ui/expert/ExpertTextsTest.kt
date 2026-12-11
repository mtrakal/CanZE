package lu.fisch.canze.ui.expert

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import lu.fisch.canze.domain.expert.ExpertFunctions

/** Every key of the catalog has a text, so the screen never shows the placeholder. */
class ExpertTextsTest :
    ShouldSpec({
        should("have a text for every function, setting, value and preset") {
            val keys = ExpertFunctions.all.flatMap { function ->
                listOf(function.key) + function.fields.map { it.key } + function.fields.flatMap { f -> f.options.map { it.key } } +
                    function.presets.map { it.key }
            }
            keys.distinct().filterNot { hasLabel(it) }.shouldBeEmpty()
            // a function has its own text, or its group has one
            ExpertFunctions.all.filterNot { it.key in FUNCTION_TEXTS || it.group in GROUP_TEXTS }.shouldBeEmpty()
            ExpertFunctions.all.mapNotNull { it.group }.filterNot { hasLabel(it) }.shouldBeEmpty()
        }
    })
