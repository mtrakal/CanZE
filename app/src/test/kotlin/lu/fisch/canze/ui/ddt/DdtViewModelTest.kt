package lu.fisch.canze.ui.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.ddt.CarMatch
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.DdtBrowserUseCase
import lu.fisch.canze.domain.ddt.DdtCarScanUseCase
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtFile
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.ddt.DdtWriteUseCase
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.expert.MemoryExpertBackups
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

@OptIn(ExperimentalCoroutinesApi::class)
class DdtViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val read = DdtRequest("Lecture Config", "220201", "620201", received = listOf(DdtItem("km", 4)))
        val write = DdtRequest("Ecriture Config", "2e02010000", "6e0201", sentItems = listOf(DdtItem("km", 4)), manual = true)
        val ecu = DdtEcu(
            "TdB_X10",
            EcuAddress("TdB_X10", 0x743, 0x763),
            requests = listOf(read, write),
            data = mapOf("km" to DdtData("km", bits = 16, scaled = true)),
        )

        fun viewModel(
            obd: FakeObdRepository = FakeObdRepository(),
            found: Result<DdtEcu> = Result.success(ecu),
            definitions: DdtDefinitions = FakeDefinitions(found.map { DdtFile.Ecu(it) }),
        ) = DdtViewModel(
            definitions,
            DdtBrowserUseCase(DdtRequestUseCase(obd)),
            DdtWriteUseCase(DdtRequestUseCase(obd), MemoryExpertBackups()),
            TestDispatcherProvider(dispatcher),
            DdtCarScanUseCase(obd),
        )

        should("read the ECUs of the car and show only the entries that fit them") {
            val ident = EcuIdent("40", "020", "0601", "0A00")
            val fits = DdtArchiveEntry("TdB_X10.json", "TdB_X10", "Tableau de bord", listOf("x10"), "51", listOf(ident))
            val other = DdtArchiveEntry("TdB_old.json", "TdB_old", "Tableau de bord", listOf("x10"), "51", listOf(EcuIdent("4", "231", "0100", "0100")))
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, DdtCarScanUseCase.IDENTIFICATION)] = ObdResponse.Data("6180383138315228303230313335305206010a00070002010088")
            val viewModel = viewModel(obd, definitions = FakeDefinitions(Result.success(DdtFile.Archive(listOf(fits, other)))))
            viewModel.onIntent(DdtIntent.Open("content://ecu.zip"))

            viewModel.onIntent(DdtIntent.ScanCar)

            viewModel.state.value.car shouldBe mapOf("51" to ident)
            viewModel.state.value.shownEntries shouldBe listOf(fits)
            viewModel.state.value.carMatches shouldBe mapOf(fits.file to CarMatch.EXACT)
            viewModel.onIntent(DdtIntent.OnlyCar(false))
            viewModel.state.value.shownEntries shouldBe listOf(fits, other)
        }

        should("open an archive, find an ECU in it and open it") {
            val tdb = DdtArchiveEntry("TdB_X10.json", "TdB_X10", "Tableau de bord", listOf("x10"))
            val abs = DdtArchiveEntry("ABS.json", "ABS", "ABS", listOf("x52"))
            val bms = DdtArchiveEntry("BMS.json", "BMS", "Batterie", listOf("x10Ph2"))
            val archive = DdtFile.Archive(listOf(abs, bms, tdb))
            val viewModel = viewModel(definitions = FakeDefinitions(Result.success(archive), mapOf(tdb.file to ecu)))

            viewModel.onIntent(DdtIntent.Open("content://ecu.zip"))
            viewModel.state.value.archive shouldBe "content://ecu.zip"
            viewModel.state.value.shownEntries shouldBe listOf(bms, tdb)
            viewModel.onIntent(DdtIntent.FilterEntries("tableau"))
            viewModel.state.value.shownEntries shouldBe listOf(tdb)
            viewModel.onIntent(DdtIntent.OnlyZoe(false))
            viewModel.onIntent(DdtIntent.FilterEntries(""))
            viewModel.state.value.shownEntries shouldBe listOf(abs, bms, tdb)

            viewModel.onIntent(DdtIntent.OpenEntry(tdb.file))
            viewModel.state.value.ecu shouldBe ecu
            viewModel.state.value.writable shouldBe setOf(write.name)
            viewModel.state.value.entries shouldBe archive.entries

            viewModel.onIntent(DdtIntent.ChooseEntry)
            viewModel.state.value.ecu.shouldBeNull()
            viewModel.state.value.onlyZoe shouldBe false

            viewModel.onIntent(DdtIntent.OpenEntry(abs.file))
            viewModel.state.value.ecu.shouldBeNull()
            viewModel.state.value.loadFailure shouldBe "no ABS.json"
        }

        should("open a definition and filter its requests") {
            val viewModel = viewModel()

            viewModel.onIntent(DdtIntent.Open("content://file"))
            viewModel.state.value.ecu shouldBe ecu

            viewModel.onIntent(DdtIntent.Filter(" ecriture"))
            viewModel.state.value.requests shouldBe listOf(write)
        }

        should("show why a file can't be opened") {
            val viewModel = viewModel(found = Result.failure(IllegalArgumentException("no CAN ids")))

            viewModel.onIntent(DdtIntent.Open("content://file"))

            viewModel.state.value.ecu.shouldBeNull()
            viewModel.state.value.loading shouldBe false
            viewModel.state.value.loadFailure shouldBe "no CAN ids"
        }

        should("read a request and keep its values") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("62020103e8")
            val viewModel = viewModel(obd)
            viewModel.onIntent(DdtIntent.Open("content://file"))

            viewModel.onIntent(DdtIntent.Read(read.name))

            viewModel.state.value.running.shouldBeNull()
            viewModel.state.value.readings shouldBe mapOf(read.name to DdtReading.Values(mapOf("km" to DdtValue.Number(1_000.0))))
        }

        should("edit, confirm, write, then restore the backup") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("62020103e8")
            obd.answers[FrameId(0x763, "6e020107d0")] = ObdResponse.Data("6e0201")
            obd.answers[FrameId(0x763, "6e020103e8")] = ObdResponse.Data("6e0201")
            val viewModel = viewModel(obd)
            viewModel.onIntent(DdtIntent.Open("content://file"))
            viewModel.state.value.writable shouldBe setOf(write.name)

            viewModel.onIntent(DdtIntent.Edit(write.name))
            viewModel.state.value.edit shouldBe DdtEdit(write.name, mapOf("km" to "1000"))
            viewModel.onIntent(DdtIntent.Input("km", "x"))
            viewModel.onIntent(DdtIntent.AskWrite)
            viewModel.state.value.edit?.invalid shouldBe listOf("km")
            viewModel.onIntent(DdtIntent.Input("km", "2000"))
            viewModel.onIntent(DdtIntent.AskWrite)
            viewModel.state.value.edit?.confirming shouldBe true
            obd.requests.none { it.responseId?.startsWith("6e") == true } shouldBe true

            viewModel.onIntent(DdtIntent.ConfirmWrite)
            obd.requests.any { it.responseId == "6e020107d0" } shouldBe true
            viewModel.state.value.review?.backup?.values shouldBe mapOf("km" to DdtValue.Number(1_000.0))

            viewModel.onIntent(DdtIntent.Revert)
            obd.requests.last() shouldBe FrameId(0x763, "6e020103e8")
            viewModel.state.value.review.shouldBeNull()
            viewModel.state.value.writeStatus shouldBe DdtWriteStatus.Restored(write.name)
        }

        should("restore a backup from the list after the confirmation") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("62020103e8")
            obd.answers[FrameId(0x763, "6e020107d0")] = ObdResponse.Data("6e0201")
            obd.answers[FrameId(0x763, "6e020103e8")] = ObdResponse.Data("6e0201")
            val viewModel = viewModel(obd)
            viewModel.onIntent(DdtIntent.Open("content://file"))
            viewModel.onIntent(DdtIntent.Edit(write.name))
            viewModel.onIntent(DdtIntent.Input("km", "2000"))
            viewModel.onIntent(DdtIntent.AskWrite)
            viewModel.onIntent(DdtIntent.ConfirmWrite)
            viewModel.onIntent(DdtIntent.Keep)
            val backup = viewModel.state.value.backups.single()
            viewModel.state.value.restorable shouldBe setOf(backup.id)

            viewModel.onIntent(DdtIntent.Restore(backup.id))
            viewModel.state.value.restoring shouldBe backup
            obd.requests.last() shouldBe FrameId(0x763, "620201")

            viewModel.onIntent(DdtIntent.ConfirmRestore)

            obd.requests.last() shouldBe FrameId(0x763, "6e020103e8")
            viewModel.state.value.restoreStatus shouldBe DdtWriteStatus.Restored(backup.function)
            viewModel.state.value.backups.single().restored shouldBe true
        }

        should("write nothing on No") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0")
            obd.answers[FrameId(0x763, "620201")] = ObdResponse.Data("62020103e8")
            val viewModel = viewModel(obd)
            viewModel.onIntent(DdtIntent.Open("content://file"))
            viewModel.onIntent(DdtIntent.Edit(write.name))
            viewModel.onIntent(DdtIntent.AskWrite)

            viewModel.onIntent(DdtIntent.CancelWrite)
            viewModel.onIntent(DdtIntent.ConfirmWrite)

            viewModel.state.value.edit.shouldBeNull()
            obd.requests.none { it.responseId?.startsWith("6e") == true } shouldBe true
        }
    })

/** Definitions that open [found] and the ECUs of [entries] (by file). */
private class FakeDefinitions(private val found: Result<DdtFile>, private val entries: Map<String, DdtEcu> = emptyMap()) : DdtDefinitions {
    override suspend fun open(location: String) = found

    override suspend fun openEntry(location: String, entry: String): Result<DdtEcu> =
        entries[entry]?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("no $entry"))
}
