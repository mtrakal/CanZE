package lu.fisch.canze.ui.expert

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.domain.expert.FakeEcu
import lu.fisch.canze.domain.expert.MemoryExpertBackups

/** Read, pick, confirm and write; the cards and backups as the state shows them. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpertViewModelTest :
    ShouldSpec({
        val dispatcher = UnconfinedTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        val rlink = ExpertFunctions.R_LINK_PROJECTION
        val key = rlink.key

        class Fixture(car: Car = Car.ZOE_R90) {
            val ecu = FakeEcu(rlink.ecu, mapOf(rlink.did to "24"))
            val backups = MemoryExpertBackups()
            val viewModel = ExpertViewModel(ExpertConfigUseCase(ecu, backups), backups, car, listOf(rlink), TestDispatcherProvider(dispatcher))

            fun card() = viewModel.state.value.cards.single()
        }

        should("mark the functions not checked for the car") {
            Fixture(Car.ZOE_PH2).card().supported shouldBe false
            Fixture().card().supported shouldBe true
        }

        should("read the record") {
            val f = Fixture()

            f.viewModel.onIntent(ExpertIntent.Read(key))

            f.card().record shouldBe listOf(0x24)
            f.card().status shouldBe ExpertStatus.Read
            f.card().value(rlink.fields.first { it.key == ExpertFunctions.ANDROID_AUTO }) shouldBe 0
        }

        should("write the picked values only after the confirmation, keeping a backup") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Pick(key, ExpertFunctions.ANDROID_AUTO, 1))

            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.state.value.pending shouldBe PendingWrite.Function(key)
            f.ecu.records[rlink.did] shouldBe "24"

            f.viewModel.onIntent(ExpertIntent.Confirm)
            f.ecu.records[rlink.did] shouldBe "64"
            f.card().status shouldBe ExpertStatus.Written
            f.card().edits shouldBe emptyMap()
            f.viewModel.state.value.pending.shouldBeNull()
            f.viewModel.state.value.backups.single().before shouldBe "24"
        }

        should("ask after a write whether to keep it, and write the backup back on request") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Pick(key, ExpertFunctions.ANDROID_AUTO, 1))
            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.onIntent(ExpertIntent.Confirm)
            f.viewModel.state.value.review?.before shouldBe "24"

            f.viewModel.onIntent(ExpertIntent.Revert)

            f.viewModel.state.value.review.shouldBeNull()
            f.ecu.records[rlink.did] shouldBe "24"
            f.viewModel.state.value.backupStatus shouldBe ExpertStatus.Restored
            f.card().record shouldBe listOf(0x24)
        }

        should("keep the write when the user says everything is fine") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Pick(key, ExpertFunctions.ANDROID_AUTO, 1))
            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.onIntent(ExpertIntent.Confirm)

            f.viewModel.onIntent(ExpertIntent.Keep)

            f.viewModel.state.value.review.shouldBeNull()
            f.ecu.records[rlink.did] shouldBe "64"
            f.viewModel.state.value.backups.single().restored shouldBe false
        }

        should("reset the service reminder to the configured interval") {
            val service = ExpertFunctions.SERVICE_REMINDER
            // 100 km / 16 days left; the interval is 15000 km / 365 days
            val ecu = FakeEcu(service.ecu, mapOf("0202" to "00640010", "0201" to "3a98016d"))
            val backups = MemoryExpertBackups()
            val viewModel = ExpertViewModel(ExpertConfigUseCase(ecu, backups), backups, Car.ZOE_R90, listOf(service), TestDispatcherProvider(dispatcher))
            fun card() = viewModel.state.value.cards.single()

            viewModel.onIntent(ExpertIntent.Read(service.key))
            card().value(service.fields[0]) shouldBe 100
            viewModel.onIntent(ExpertIntent.Preset(service.key, "service_reset"))
            card().changes shouldBe mapOf("service_km" to 15_000, "service_days" to 365)

            viewModel.onIntent(ExpertIntent.Write(service.key))
            viewModel.onIntent(ExpertIntent.Confirm)

            ecu.records["0202"] shouldBe "3a98016d"
            ecu.records["0201"] shouldBe "3a98016d"
            viewModel.state.value.review?.before shouldBe "00640010"
        }

        should("write nothing when cancelled") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Preset(key, "android_auto_on"))
            f.viewModel.onIntent(ExpertIntent.Write(key))

            f.viewModel.onIntent(ExpertIntent.Cancel)

            f.ecu.records[rlink.did] shouldBe "24"
            f.card().changes.keys shouldBe setOf("siri", ExpertFunctions.ANDROID_AUTO, ExpertFunctions.MIRRORLINK)
            f.backups.entries.shouldBeEmpty()
        }

        should("not ask to write before a read or without changes") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Pick(key, ExpertFunctions.ANDROID_AUTO, 1))
            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.state.value.pending.shouldBeNull()

            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.state.value.pending.shouldBeNull()
        }

        should("ignore picks of settings that are not writable") {
            val tcu = ExpertFunctions.TCU_SERVICES
            val ecu = FakeEcu(tcu.ecu, mapOf(tcu.did to "0000000000"))
            val backups = MemoryExpertBackups()
            val viewModel = ExpertViewModel(ExpertConfigUseCase(ecu, backups), backups, Car.ZOE_R90, listOf(tcu), TestDispatcherProvider(dispatcher))

            viewModel.onIntent(ExpertIntent.Pick(tcu.key, "remote_hvac", 2))

            viewModel.state.value.cards.single().edits shouldBe emptyMap()
        }

        should("restore a backup after the confirmation and show the record of the card") {
            val f = Fixture()
            f.viewModel.onIntent(ExpertIntent.Read(key))
            f.viewModel.onIntent(ExpertIntent.Pick(key, ExpertFunctions.ANDROID_AUTO, 1))
            f.viewModel.onIntent(ExpertIntent.Write(key))
            f.viewModel.onIntent(ExpertIntent.Confirm)
            f.viewModel.onIntent(ExpertIntent.Keep)

            f.viewModel.onIntent(ExpertIntent.Restore(f.viewModel.state.value.backups.single()))
            f.viewModel.onIntent(ExpertIntent.Confirm)

            f.ecu.records[rlink.did] shouldBe "24"
            f.viewModel.state.value.backupStatus shouldBe ExpertStatus.Restored
            f.card().record shouldBe listOf(0x24)
            f.viewModel.state.value.backups.single().restored shouldBe true
        }

        should("read the ECU version with the first read and tell whether the layout was checked for it") {
            val language = ExpertFunctions.CLUSTER_LANGUAGE
            val ecu = FakeEcu(language.ecu, mapOf(language.did to "30"))
            val backups = MemoryExpertBackups()
            val viewModel = ExpertViewModel(ExpertConfigUseCase(ecu, backups), backups, Car.ZOE_R90, listOf(language), TestDispatcherProvider(dispatcher))
            fun card() = viewModel.state.value.cards.single()

            viewModel.onIntent(ExpertIntent.Read(language.key))
            card().identified shouldBe true
            card().ident.shouldBeNull()
            card().verified shouldBe false

            // the cluster of a ZOE R90 (tested in the car)
            ecu.ident = CLUSTER_IDENT
            viewModel.onIntent(ExpertIntent.Read(language.key))
            card().ident shouldBe EcuIdent("40", "020", "0601", "0A00")
            card().verified shouldBe true
        }

        should("not write a record whose value is none of the known ones") {
            val language = ExpertFunctions.CLUSTER_LANGUAGE
            val ecu = FakeEcu(language.ecu, mapOf(language.did to "05")).apply { ident = CLUSTER_IDENT }
            val backups = MemoryExpertBackups()
            val viewModel = ExpertViewModel(ExpertConfigUseCase(ecu, backups), backups, Car.ZOE_R90, listOf(language), TestDispatcherProvider(dispatcher))

            viewModel.onIntent(ExpertIntent.Read(language.key))
            viewModel.state.value.cards.single().unknownFields.map { it.key } shouldBe listOf(language.key)
            viewModel.onIntent(ExpertIntent.Pick(language.key, language.key, 48))
            viewModel.onIntent(ExpertIntent.Write(language.key))

            viewModel.state.value.pending.shouldBeNull()
            ecu.records[language.did] shouldBe "05"
        }

        should("show a failure on the card") {
            val f = Fixture()
            f.ecu.refuse["626c1c"] = "7f2231"

            f.viewModel.onIntent(ExpertIntent.Read(key))

            f.card().status.shouldBeInstanceOf<ExpertStatus.Failed>()
        }
    })

/** The `21 80` answer of the cluster of a ZOE R90: diagnostic version 40, supplier 020, software 0601, version 0A00. */
private const val CLUSTER_IDENT = "6180383138315228303230313335305206010a00070002010088"
