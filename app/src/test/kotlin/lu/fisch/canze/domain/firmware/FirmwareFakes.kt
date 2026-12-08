package lu.fisch.canze.domain.firmware

/** Test double: [listed] for the screen, [all] for the dump; loads are recorded in [calls]. */
class FakeFirmwareDefinitions(
    private val listed: List<FirmwareEcu> = emptyList(),
    private val all: List<FirmwareEcu> = listed,
    override val isPh2: Boolean = false,
    override val pokeSecureGateway: Boolean = false,
) : FirmwareDefinitions {
    val calls = mutableListOf<String>()

    override fun listedEcus() = listed

    override fun allEcus() = all

    override fun loadAssets(folder: String) {
        calls += "loadAssets $folder"
    }

    override fun loadCar(withEcus: Boolean) {
        calls += "loadCar ecus=$withEcus"
    }
}

/** Test double: the written [lines]; [opens] decides whether a file could be created. */
class FakeFirmwareDump(var opens: Boolean = true) : FirmwareDump {
    val lines = mutableListOf<String>()
    var opened = 0
    var closed = 0

    override fun open(): Boolean {
        opened++
        return opens
    }

    override fun write(line: String) {
        lines += line
    }

    override fun close() {
        closed++
    }
}
