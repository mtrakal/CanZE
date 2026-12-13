package lu.fisch.canze.domain.expert

import lu.fisch.canze.domain.ddt.EcuIdent

/**
 * The ECU versions (KWP2000 identification `21 80`: diagnostic version, supplier, software version,
 * version) the layouts of [ExpertFunctions] were checked for. "From" lists are the versions the
 * DDT4All definition a function comes from applies to; "tested" ones were tried in a car.
 */
internal object ExpertVersions {
    /** `TCU_GEN2_V3.2`. */
    val TCU: List<EcuIdent> = idents(
        "17 284 0980 0503", "17 284 0980 0504", "17 284 0980 0505", "17 284 0980 0506", "17 284 0980 0507",
        "17 284 0980 0508", "17 284 0980 0509", "17 284 0980 0510", "8 284 0880 0409", "8 284 0880 0410",
        "8 284 0880 0411", "8 284 0980 0502", "8 284 1274 0203", "8 284 1386 0412", "8 284 1495 0100",
        "8 284 1567 0416", "8 284 6002 0200", "8 284 6002 0201", "8 284 6002 0202", "8 284 6002 0203",
        "8 284 6104 0411", "8 284 6107 0416",
    )

    /** `MFD_v5.x` (all of them). */
    val R_LINK: List<EcuIdent> = idents(
        "14 329 2D3C 4523", "14 329 333A 4407", "14 329 333A 452F", "14 329 383C 4528", "14 329 383C 452D",
        "14 329 3C3C 4522", "14 329 3C3C 4528", "14 329 3C3C 452D", "20 329 2C3C 452D", "20 329 2D3C 4523",
        "20 329 2D3C 452D", "20 329 2D3C 452E", "20 329 2D3C 452F", "20 329 3838 11F1", "20 329 3838 452F",
        "20 329 383C 4528", "20 329 383C 452D", "20 329 383C 452E", "20 329 383C 452F", "20 329 3C3C 4522",
        "20 329 3C3C 4528", "20 329 3C3C 452D", "20 329 3C3C 452F",
    )

    /**
     * `TdB_X10_V1.12`, and tested: 40 020 0601 0A00 (ZOE R90, 2026-12: clock and outside
     * temperature switched on and off as the definition says).
     */
    val CLUSTER: List<EcuIdent> = idents(
        "24 020 0100 0100", "24 020 0203 0203", "24 020 0203 0303", "24 020 0402 0402", "24 020 0500 0500",
        "24 020 0501 0501", "24 020 0501 0502", "24 020 0600 0600", "40 020 0603 0603", "44 020 0700 0700",
        "44 020 0800 0800", "40 020 0601 0A00",
    )

    /** `EVC_3180_RH1_900_V2.1`. */
    val EVC: List<EcuIdent> = idents(
        "20 001 0201 0800", "20 001 0201 0810", "20 001 0201 0830", "20 001 0201 0840", "20 001 0201 0910",
        "20 001 0201 0930", "20 001 0201 0940", "20 001 0201 0970", "4 001 0201 0730", "4 001 0201 0800",
        "4 001 0201 0810", "4 001 0201 0830", "4 001 0201 0840", "4 001 0201 0910", "4 001 0201 0930",
        "4 001 0201 0940",
    )

    /** Identifications written "diagVersion supplier soft version". */
    private fun idents(vararg texts: String): List<EcuIdent> = texts.map { text ->
        val (diag, supplier, soft, version) = text.split(" ")
        EcuIdent(diag, supplier, soft, version)
    }
}
