package lu.fisch.canze.actors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import lu.fisch.canze.CanZeApplication;
import lu.fisch.canze.classes.Sid;
import lu.fisch.canze.domain.car.CarInfo;

/**
 * Loads the Dacia Spring definitions (assets/Spring) through the real CSV loaders and checks
 * that every field the Spring screens, Android Auto and safe driving mode ask for exists.
 */
public class SpringAssetsTest {

    private static final File SPRING = new File("src/main/assets/Spring");
    private static final double DELTA = 1e-9;
    private static int previousCar;

    @BeforeClass
    public static void loadSpring() throws Exception {
        previousCar = CanZeApplication.getContainer().getAppState().getCar();
        CanZeApplication.getContainer().getAppState().setCar(CarInfo.CAR_SPRING);
        resetSingletons();
        // the constructors try to load the default assets, which fails quietly without a context
        Ecus ecus = Ecus.getInstance();
        Frames frames = Frames.getInstance();
        Fields fields = Fields.getInstance();
        ecus.getAllEcus().clear();
        frames.getAllFrames().clear();
        fields.getAllFields().clear();

        for (String line : lines("_Ecus.csv")) ecus.fillOneLine(line);
        for (String line : lines("_Frames.csv")) frames.fillOneLine(line);
        for (String line : lines("_Fields.csv")) fields.fillOneLine(line);
        // the virtual fields the Spring changes (the range ones need the database, so not all)
        for (String id : new String[]{"6100", "6101", "610a", "610b", "610c", "6103", "6105", "6109", "610d"}) {
            fields.addVirtualField(id);
        }
    }

    @AfterClass
    public static void restore() throws Exception {
        resetSingletons();
        CanZeApplication.getContainer().getAppState().setCar(previousCar);
    }

    private static void resetSingletons() throws Exception {
        for (Class<?> c : new Class<?>[]{Ecus.class, Frames.class, Fields.class}) {
            java.lang.reflect.Field instance = c.getDeclaredField("holder");
            instance.setAccessible(true);
            instance.set(null, null);
        }
    }

    private static List<String> lines(String name) throws IOException {
        return Files.readAllLines(new File(SPRING, name).toPath(), StandardCharsets.UTF_8);
    }

    @Test
    public void springIsItsOwnModel() {
        assertTrue(CarInfo.isSpring());
        assertEquals("Spring/", CarInfo.getAssetPrefix());
    }

    @Test
    public void everyEcuHasItsDiagnosticFiles() {
        List<String> missing = new ArrayList<>();
        for (Ecu ecu : Ecus.getInstance().getAllEcus()) {
            String mnemonic = ecu.mnemonic;
            if (mnemonic.equals("VFC") || mnemonic.equals("FFC")) continue; // CanZE internals
            for (String suffix : new String[]{"_Fields.csv", "_Dtcs.csv", "_Tests.csv"}) {
                if (!new File(SPRING, mnemonic + suffix).isFile()) missing.add(mnemonic + suffix);
            }
        }
        assertTrue("missing " + missing, missing.isEmpty());
        assertTrue(Ecus.getInstance().getAllEcus().size() >= 15);
    }

    @Test
    public void fieldsUsedBySpringScreensExist() {
        String[] sids = {
                // safe driving mode, Android Auto, summary
                Sid.RealSpeed, Sid.UserSoC, Sid.RealSoC, Sid.HVSoC, Sid.AvailableEnergy,
                Sid.RangeEstimate, Sid.SOHAvg, Sid.SOH, Sid.HvTemp, Sid.RealOdometer, Sid.ExternalTemp,
                // battery, heatmap, charging history, ELM test
                Sid.BatterySerial, Sid.Preamble_CellVoltages1 + 16, Sid.Preamble_CellVoltages2 + 160,
                Sid.Total_Spring_Regen_kWh, "7ec.6180.144",
                // climate
                Sid.ClimBlowerSpeed, Sid.ClimACConsumption, Sid.ClimACCompressorState,
                Sid.ClimACCompressorAuth, Sid.ClimACCompressorRPM, Sid.ClimACCompressorVoltage,
                Sid.ClimACCompressorTemp, Sid.ClimACCompressorError, Sid.ClimACCompressorInterlock,
                Sid.FreonPressure, Sid.BCBWaterTemp, Sid.BCBInternalTemp, Sid.HeatWaterTemp,
                Sid.FanCabinStatus, Sid.ETSState, Sid.FanActivation, Sid.EngineFanSpeedCounter,
                // virtual fields with Spring specific sources
                "800.6101.24", "800.610a.24", "800.610b.24", "800.610c.24", "800.6103.24",
                "800.6105.24", "800.6109.24", "800.610d.24",
        };
        List<String> missing = new ArrayList<>();
        for (String sid : sids) {
            if (Fields.getInstance().getBySID(sid) == null) missing.add(sid);
        }
        assertTrue("missing " + missing, missing.isEmpty());
    }

    @Test
    public void speedIsReadFromTheEvcByIsoTp() {
        Field speed = Fields.getInstance().getBySID(Sid.RealSpeed);
        assertNotNull(speed);
        assertTrue(speed.isIsoTp());
        assertEquals(0x7ec, speed.frame.fromId);

        // 0x0fa0 = 4000 * 0.01 km/h
        new Message(speed.frame, "6220030fa0", false).onMessageCompleteEvent();

        assertEquals(40.0, speed.getValue(), DELTA);
    }

    @Test
    public void statusFieldsCarryTheirValueList() {
        Field state = Fields.getInstance().getBySID(Sid.ClimACCompressorState);
        assertNotNull(state);
        assertTrue(state.isList());

        // bits 30..31 (bit 0 = MSB of the first byte) are the two lowest bits of byte 4: 0b11 = on
        new Message(state.frame, "62343b03", false).onMessageCompleteEvent();

        assertEquals("3:Compressor On", state.getListValue());
    }

    @Test
    public void cellVoltagesUseOneRequestPerCell() {
        // the Spring LBC answers one cell per request (229021 = cell 1 ... 22906a = cell 72),
        // but keeps the ZOE SIDs, so the heatmap and the battery graph work unchanged
        Field cell = Fields.getInstance().getBySID(Sid.Preamble_CellVoltages1 + 16);
        assertNotNull(cell);
        assertEquals("629021", cell.responseId.toLowerCase());
        assertNotNull(Fields.getInstance().getBySID(Sid.Preamble_CellVoltages2 + 160)); // cell 72
        assertEquals(null, Fields.getInstance().getBySID(Sid.Preamble_CellVoltages2 + 176)); // no cell 73

        // 0x0d05 = 3333 * 0.000976563 V
        new Message(cell.frame, "6290210d05", false).onMessageCompleteEvent();

        assertEquals(3.255, cell.getValue(), 1e-3);
    }
}
