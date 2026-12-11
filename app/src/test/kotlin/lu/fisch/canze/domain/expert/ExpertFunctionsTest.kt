package lu.fisch.canze.domain.expert

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

/** The catalog: unique keys, settings inside their record and not overlapping, presets of writable settings. */
class ExpertFunctionsTest :
    ShouldSpec({
        should("have unique function keys") {
            ExpertFunctions.all.map { it.key }.distinct().size shouldBe ExpertFunctions.all.size
        }

        for (function in ExpertFunctions.all) {
            should("keep the settings of ${function.key} inside the record, each bit used once") {
                val used = mutableSetOf<Pair<Int, Int>>()
                val problems = mutableListOf<String>()
                for (field in function.fields) {
                    if (field.bits.byte >= function.length) problems += "${field.key} outside of the record"
                    for (bit in field.bits.offset until field.bits.offset + field.bits.count) {
                        if (!used.add(field.bits.byte to bit)) problems += "${field.key} overlaps at ${field.bits.byte}.$bit"
                    }
                }
                problems.shouldBeEmpty()
            }

            should("set only writable settings with known values in the presets of ${function.key}") {
                val problems = function.presets.flatMap { preset ->
                    preset.values.mapNotNull { (key, value) ->
                        val field = function.fields.firstOrNull { it.key == key }
                        when {
                            field == null -> "${preset.key}: unknown $key"
                            !field.writable -> "${preset.key}: $key is not writable"
                            field.options.none { it.value == value } -> "${preset.key}: $key has no value $value"
                            else -> null
                        }
                    }
                }
                problems.shouldBeEmpty()
            }
        }

        should("place the GBA charge inhibition as DDT4All (TCU_GEN2_V3.2: firstbyte 6, bitoffset 2, 2 bits)") {
            val field = ExpertFunctions.TCU_SERVICES.fields.first { it.key == ExpertFunctions.CHARGE_INHIBITION }
            // firstbyte counts the 3 bytes of the echo 62 6C 6F
            field.bits shouldBe ConfigBits(byte = 6 - 4, offset = 2, count = 2)
            field.writable shouldBe true
            field.options.filter { it.dangerous }.map { it.key } shouldBe listOf("activated")
        }

        should("enable Android Auto with the community value C4") {
            val function = ExpertFunctions.R_LINK_PROJECTION
            val preset = function.presets.single()
            val record = function.fields.filter { it.key in preset.values }.fold(listOf(0x00)) { r, f -> f.bits.write(r, preset.values.getValue(f.key)) }
            record shouldBe listOf(0xc4)
        }
    })
