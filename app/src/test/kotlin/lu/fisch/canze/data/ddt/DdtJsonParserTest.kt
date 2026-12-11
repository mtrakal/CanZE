package lu.fisch.canze.data.ddt

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.obd.EcuAddress

/** A cut-down cluster definition in the DDT4All format. */
class DdtJsonParserTest :
    ShouldSpec({
        val cluster = """
            {
              "ecuname": "TdB_test",
              "endian": "Big",
              "obd": {"protocol": "CAN", "send_id": "743", "recv_id": "763"},
              "autoidents": [],
              "devices": {},
              "data": {
                "Distance": {"lists": {"0": "Km", "16": "Miles"}},
                "Service km": {"bitscount": 16, "scaled": true, "bytescount": 2, "unit": "km", "step": 1, "offset": 0},
                "VIN": {"bytesascii": true, "bytescount": 17}
              },
              "requests": [
                {"name": "DataRead.Distance", "sentbytes": "220104", "replybytes": "620104", "minbytes": 4,
                 "deny_sds": [], "receivebyte_dataitems": {"Distance": {"firstbyte": 4, "ref": true}}},
                {"name": "DataWrite.Distance", "sentbytes": "2E010400", "replybytes": "6E0104", "minbytes": 3,
                 "manualsend": true, "deny_sds": [], "sendbyte_dataitems": {"Distance": {"firstbyte": 4, "bitoffset": 0, "endian": "Little"}}}
              ]
            }
        """.trimIndent()

        should("read the address, the requests and the data") {
            val ecu = DdtJsonParser.parse(cluster)

            ecu.name shouldBe "TdB_test"
            ecu.address shouldBe EcuAddress("TdB_test", 0x743, 0x763)
            ecu.littleEndian shouldBe false

            val read = ecu.request("DataRead.Distance").shouldNotBeNull()
            read.sent shouldBe "220104"
            read.minBytes shouldBe 4
            read.manual shouldBe false
            read.received shouldBe listOf(DdtItem("Distance", 4))

            val write = ecu.request("DataWrite.Distance").shouldNotBeNull()
            write.sent shouldBe "2e010400"
            write.reply shouldBe "6e0104"
            write.manual shouldBe true
            write.sentItems shouldBe listOf(DdtItem("Distance", 4, 0, littleEndian = true))

            ecu.data["Distance"] shouldBe DdtData("Distance", list = mapOf(0L to "Km", 16L to "Miles"))
            ecu.data["Service km"] shouldBe DdtData("Service km", bits = 16, bytes = 2, scaled = true, unit = "km")
            ecu.data["VIN"] shouldBe DdtData("VIN", bytes = 17, ascii = true)
        }

        should("refuse JSON that is no ECU definition") {
            shouldThrow<IllegalArgumentException> { DdtJsonParser.parse("""{"ecuname": "x"}""") }
            shouldThrow<IllegalArgumentException> { DdtJsonParser.parse("not json") }
        }
    })
