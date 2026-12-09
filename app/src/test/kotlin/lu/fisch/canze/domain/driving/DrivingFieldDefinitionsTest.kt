package lu.fisch.canze.domain.driving

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContain
import java.io.File

/**
 * Every field file a car can load defines the ECO mode field: the ELM327 on a Ph1 ZOE uses
 * `_FieldsAlt.csv`, not `_Fields.csv`, so a field added only to one of them is missing in the car.
 */
class DrivingFieldDefinitionsTest :
    ShouldSpec({
        listOf("ZOE/_Fields.csv", "ZOE/_FieldsAlt.csv", "ZOE_Ph2/_Fields.csv", "Spring/_Fields.csv").forEach { name ->
            should("define the ECO mode field in $name") {
                sidsOf(File(ASSETS, name)) shouldContain ObserveDrivingUseCase.ECO_MODE
            }
        }
    })

private val ASSETS = File("src/main/assets")

private const val COLUMN_SID = 0
private const val COLUMN_ID = 1
private const val COLUMN_FROM = 2
private const val COLUMN_RESPONSE = 9

/** The SIDs as `Fields` builds them: the first column, or `id.response.from` when it is empty. */
private fun sidsOf(file: File): Set<String> = file
    .readLines(Charsets.UTF_8)
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .map { it.split(",") }
    .filter { it.size > COLUMN_RESPONSE }
    .map { columns ->
        columns[COLUMN_SID].ifEmpty {
            "${columns[COLUMN_ID]}.${columns[COLUMN_RESPONSE]}.${columns[COLUMN_FROM]}"
        }.lowercase()
    }.toSet()
