package com.filmsim.cn;

import android.content.res.AssetManager;
import android.os.Build;
import com.sony.scalar.sysutil.ScalarProperties;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Locale;

/** Only consider PMCA 2.x candidates. An exact model match precedes any camera access. */
final class BodyProfile {
    private static final String[] ALPHA = {
        "ILCE-7M2", "ILCE-7RM2", "ILCE-7SM2", "ILCE-7", "ILCE-7R", "ILCE-7S",
        "ILCE-6500", "ILCE-6300", "ILCE-6000", "ILCE-5100", "ILCE-5000"
    };
    private static final String[] FIXED = {
        "DSC-RX1RM2", "DSC-RX10M2", "DSC-RX10M3", "DSC-RX100M3", "DSC-RX100M4", "DSC-RX100M5",
        "DSC-HX60", "DSC-HX60V", "DSC-HX80", "DSC-HX90", "DSC-HX90V",
        "DSC-HX400", "DSC-HX400V", "DSC-WX500"
    };
    // English upstream reports only, never a promise that this Chinese build was field tested.
    private static final String[] REPORTED = {
        "ILCE-7M2", "ILCE-7RM2", "ILCE-7SM2", "ILCE-7", "ILCE-7S", "ILCE-6500"
    };
    final String model;
    final boolean compact, experimental, supported, jpegOnly;

    private static boolean contains(String[] values, String value) {
        for (String item : values) if (item.equals(value)) return true;
        return false;
    }

    BodyProfile(String name) {
        String id = name == null ? "" : name.trim().toUpperCase(Locale.US);
        if (id.startsWith("SONY ")) id = id.substring(5).trim();
        model = id;
        supported = contains(ALPHA, id) || contains(FIXED, id);
        compact = !id.startsWith("ILCE-7");
        experimental = !contains(REPORTED, id);
        jpegOnly = "ILCE-7S".equals(id);
    }

    // Some cameras report a generic "ScalarA" in Build.MODEL. Do not read serial numbers.
    private static final class ModelReader {
        static String read() { return ScalarProperties.getString(ScalarProperties.PROP_MODEL_NAME); }
    }

    static BodyProfile current() {
        String model = null;
        try {
            model = ModelReader.read();
        } catch (LinkageError unavailable) {
            // Missing firmware class or method.
        } catch (RuntimeException unavailable) {
            // Unavailable system property.
        }
        if (model == null || model.trim().length() == 0 || "ScalarA".equalsIgnoreCase(model.trim())) {
            model = Build.MODEL;
        }
        return new BodyProfile(model);
    }

    boolean allowsTarget(AssetManager assets) {
        if (!supported) return false;
        try {
            BufferedReader input = new BufferedReader(new InputStreamReader(
                    assets.open("target-body.txt"), "US-ASCII"));
            try {
                String target = input.readLine();
                return input.readLine() == null && ("AUTO".equals(target) || model.equals(target));
            } finally {
                input.close();
            }
        } catch (IOException invalid) {
            return false;
        }
    }
}
