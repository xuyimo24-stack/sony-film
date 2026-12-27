package com.filmsim.cn;

import android.hardware.Camera;
import com.sony.scalar.hardware.CameraEx;
import java.util.ArrayList;
import java.util.List;

/** Sony uses the normal focus-mode for AF/DMF/MF and an additional AF drive setting. */
final class FocusModes {
    private static final String AUTO = "auto", S = "af-s", C = "af-c", A = "af-a";
    private static final String DMF = "dmf", MF = "manual";
    private final List<String> choices = new ArrayList<String>();
    private String current = "";
    private String requested;
    private boolean useDrive;

    private static boolean drive(String mode) {
        return S.equals(mode) || C.equals(mode) || A.equals(mode);
    }

    private static boolean offers(List<?> values, String value) {
        return values != null && values.contains(value);
    }

    /** Null or unknown is never assumed to mean AF-S. MF and DMF take precedence over cached AF values. */
    private static String read(CameraEx camera, Camera.Parameters p) {
        String mode = p.getFocusMode();
        if (MF.equals(mode) || DMF.equals(mode) || drive(mode)) return mode;
        if (!AUTO.equals(mode) && mode != null && mode.length() != 0) return "";
        try {
            String sub = camera.createParametersModifier(p).getAutoFocusMode();
            if (drive(sub)) return sub;
        } catch (RuntimeException ignored) {
        } catch (LinkageError ignored) { }
        return AUTO.equals(mode) ? AUTO : "";
    }

    boolean observe(CameraEx camera, Camera.Parameters p) {
        String before = current;
        try { current = read(camera, p); }
        catch (RuntimeException error) { current = ""; }
        catch (LinkageError error) { current = ""; }
        return !before.equals(current);
    }

    void refresh(CameraEx camera, boolean a7ii) {
        choices.clear();
        current = "";
        if (camera == null) return;
        try {
            Camera.Parameters p = camera.getNormalCamera().getParameters();
            observe(camera, p);
            if (current.length() == 0) return;
            Camera.Parameters supported = camera.getSupportedParameters();
            List<?> basic = supported.getSupportedFocusModes();
            List<?> drives = null;
            try { drives = camera.createParametersModifier(supported).getSupportedAutoFocusModes(); }
            catch (RuntimeException ignored) { }
            catch (LinkageError ignored) { }
            boolean auto = offers(basic, AUTO) || (basic == null && AUTO.equals(p.getFocusMode()));
            useDrive = auto && (offers(drives, S) || offers(drives, C) || offers(drives, A));
            for (String mode : new String[]{S, C, A}) {
                if (a7ii && A.equals(mode)) continue;
                if (offers(useDrive ? drives : basic, mode)) choices.add(mode);
            }
            if (auto && choices.isEmpty()) choices.add(AUTO);
            if (offers(basic, DMF)) choices.add(DMF);
            if (offers(basic, MF)) choices.add(MF);
        } catch (RuntimeException ignored) { choices.clear(); }
        catch (LinkageError ignored) { choices.clear(); }
    }

    String label() {
        if (S.equals(current)) return "AF-S    单次对焦";
        if (C.equals(current)) return "AF-C    连续对焦";
        if (A.equals(current)) return "AF-A    自动切换";
        if (DMF.equals(current)) return "DMF    直接手动对焦";
        if (MF.equals(current)) return "MF    手动对焦";
        if (AUTO.equals(current)) return "AF    自动对焦";
        return "机身设置";
    }

    String hint() {
        if (!canChange()) return "请检查镜头或机身设置";
        if (S.equals(current)) return "左右切换    拍静物";
        if (C.equals(current)) return "左右切换    拍运动";
        if (DMF.equals(current)) return "左右切换    自动对焦后手动微调";
        if (MF.equals(current)) return "左右切换    转动对焦环";
        return "左右切换";
    }

    boolean manual() { return MF.equals(current); }

    private boolean canChange() {
        return !choices.isEmpty() && (choices.size() > 1 || !choices.contains(current));
    }

    /** Only restore a successful user choice after in-app playback, never across application launches. */
    void reset() { requested = null; choices.clear(); current = ""; }

    void reopen(CameraEx camera, boolean a7ii) {
        refresh(camera, a7ii);
        if (requested != null && !current.equals(requested)) {
            if (!choices.contains(requested) || !apply(camera, requested)) requested = null;
        }
    }

    String step(CameraEx camera, boolean a7ii, int direction) {
        refresh(camera, a7ii);
        if (!canChange()) return "当前无法切换对焦模式";
        int pos = choices.indexOf(current), count = choices.size();
        if (pos < 0) pos = direction > 0 ? -1 : 0;
        String next = choices.get((pos + direction + count) % count);
        requested = null;
        if (!apply(camera, next)) return "切换未确认，请检查镜头或机身设置";
        requested = current;
        return null;
    }

    private boolean apply(CameraEx camera, String next) {
        boolean submitted = false;
        try {
            Camera.Parameters change = camera.createEmptyParameters();
            if (drive(next) && useDrive) {
                change.setFocusMode(AUTO);
                camera.createParametersModifier(change).setAutoFocusMode(next);
            } else {
                change.setFocusMode(next);
            }
            camera.getNormalCamera().setParameters(change);
            submitted = true;
        } catch (RuntimeException ignored) {
        } catch (LinkageError ignored) { }
        current = "";
        try { observe(camera, camera.getNormalCamera().getParameters()); }
        catch (RuntimeException ignored) { }
        catch (LinkageError ignored) { }
        return submitted && next.equals(current);
    }
}
