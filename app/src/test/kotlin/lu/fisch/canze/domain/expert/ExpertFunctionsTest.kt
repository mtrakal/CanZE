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
                        // a number (no options) takes any value
                        when {
                            field == null -> "${preset.key}: unknown $key"
                            !field.writable -> "${preset.key}: $key is not writable"
                            field.options.isNotEmpty() && field.options.none { it.value == value } -> "${preset.key}: $key has no value $value"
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

        should("place the water pump counters as EVC_3180_RH1_900_V2.1 (32 bits at firstbyte 4)") {
            listOf(ExpertFunctions.WATER_PUMP_LOW to "3349", ExpertFunctions.WATER_PUMP_MIDDLE to "334a", ExpertFunctions.WATER_PUMP_HIGH to "334b")
                .forEach { (function, did) ->
                    function.ecu shouldBe ExpertFunctions.EVC
                    function.did shouldBe did
                    function.length shouldBe 4
                    function.fields.single().bits shouldBe ConfigBits(0, 0, 32)
                }
            ConfigBits(0, 0, 32).read(listOf(0xff, 0xff, 0xff, 0xfe)) shouldBe -2
            ConfigBits(0, 0, 32).write(listOf(0x12, 0x34, 0x56, 0x78), 0) shouldBe listOf(0, 0, 0, 0)
        }

        should("read the cluster settings as TdB_X10_V1.12 (DID 01xx, firstbyte 4, 8 bits, values of its lists)") {
            val expected = mapOf(
                ExpertFunctions.CLUSTER_CLOCK to ("0121" to listOf(0, 16, 32)),
                ExpertFunctions.CLUSTER_OUTSIDE_TEMPERATURE to ("0122" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_DISTANCE_UNIT to ("0104" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_PRESSURE_UNIT to ("0107" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_BLINKER_SOUND to ("0116" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_OVERSPEED to ("010f" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_REAR_WIPER to ("0119" to listOf(0, 16)),
                ExpertFunctions.CLUSTER_TPMS to ("010e" to listOf(0, 16, 32)),
                ExpertFunctions.CLUSTER_CRUISE to ("0108" to listOf(0, 16, 32, 48)),
                ExpertFunctions.CLUSTER_PARK_ASSIST to ("010d" to listOf(0, 16, 32)),
            )
            for ((function, definition) in expected) {
                function.ecu shouldBe ExpertFunctions.CLUSTER
                function.did shouldBe definition.first
                function.length shouldBe 1
                function.fields.single().bits shouldBe ConfigBits(0, 0, 8)
                function.fields.single().options.map { it.value } shouldBe definition.second
            }
            ExpertFunctions.CLUSTER_LANGUAGE.fields.single().options.size shouldBe 23
            ExpertFunctions.CLUSTER_LANGUAGE.fields.single().options.first { it.key == "language_cs" }.value shouldBe 153
            ExpertFunctions.CLUSTER_TPMS.fields.single().options.filter { it.dangerous }.map { it.key } shouldBe listOf("tpms_off")
        }
    })
