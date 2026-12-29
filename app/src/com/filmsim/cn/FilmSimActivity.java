// Film Sim CN revision, 2026-12-27. Chinese UI, separate storage and selection handling.
package com.filmsim.cn;

import android.app.Activity;
import android.app.DAConnectionManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.util.Pair;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import java.util.Locale;

import com.sony.scalar.graphics.OptimizedImage;
import com.sony.scalar.graphics.OptimizedImageFactory;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.media.AvindexContentInfo;
import com.sony.scalar.media.MediaRecorder;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.sysutil.KeyStatus;
import com.sony.scalar.sysutil.ScalarInput;
import com.sony.scalar.sysutil.didep.Gpelibrary;
import com.sony.scalar.widget.OptimizedImageView;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Film Sim: applies film looks through the camera's own image pipeline (tone curve + colour matrix),
 * so the viewfinder, JPEGs and anything else the ISP renders carry the look.
 *
 * Controls (A7 II): rear dial = shutter (S/M) or exposure comp (P/A), front dial = ISO (both can be changed in the menu),
 * control wheel = film, Fn = menu (brand, film, strength, white balance, Kelvin, halation, grain, light leak:
 * up/down picks a row, left/right or the wheel changes it, C2 marks a favourite), centre = focus magnifier, C1 = compare with no look,
 * C2 = strength (favourite while in the menu), C3 = white balance, DISP/up = info on/off, Play = review photos and try films on them (up/down = film, centre = save a copy), MOVIE = record video, MENU = exit.
 */
public class FilmSimActivity extends Activity implements SurfaceHolder.Callback, CameraEx.ShutterListener {
    private static final int[] IDENTITY = {1024, 0, 0, 0, 1024, 0, 0, 0, 1024};
    private static final int[] STRENGTHS = {100, 75, 50, 25};
    // Mode dial positions as reported through ScalarInput (same values as the ISV_KEY_MODE_* scan codes).
    private static final int DIAL_AUTO = 535, DIAL_SUPERIOR_AUTO = 536, DIAL_P = 537, DIAL_S = 538, DIAL_A = 539, DIAL_M = 540;
    private static final int EV_DIAL = 620;
    private static final int MAG_STEP = 100, MAG_LIMIT = 800;

    private final BodyProfile body = BodyProfile.current();
    private final FocusModes focus = new FocusModes();
    private final boolean a7ii = "ILCE-7M2".equals(body.model);
    private boolean halfPressed, autofocusStarted;
    private final Handler handler = new Handler();

    // Only touch the live pipeline on a body that passed its checks. Track
    // individual writes so a partial failure never leaves a half-applied look.
    private boolean liveAvailable;
    private boolean gammaTouched, matrixTouched;
    private boolean resetFailed;

    private FilmLibrary library;
    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private boolean surfaceReady;
    private FinderView finder;
    private FinderLayout ui;
    private boolean pendingSelection;

    private CameraEx camera;
    private boolean takingPicture;
    private boolean pausing;

    // Look state
    private FilmLibrary.Film film;
    private FilmLibrary.Look look;
    private int strength = 100;
    private boolean bypass;
    private boolean overlay = true;

    // Fn menu: one row per setting
    private static final String[] MENU_ROWS = {"系列", "胶片", "强度", "对焦模式", "白平衡", "色温", "动态范围", "光晕", "颗粒",
            "漏光", "保存尺寸", "前拨轮", "后拨轮", "RAW 格式"};
    private static final int ROW_BRAND = 0, ROW_FILM = 1, ROW_STRENGTH = 2, ROW_FOCUS = 3, ROW_WB = 4, ROW_KELVIN = 5, ROW_DRO = 6,
            ROW_HALATION = 7, ROW_GRAIN = 8, ROW_LEAK = 9, ROW_SIZE = 10, ROW_FRONT = 11, ROW_REAR = 12, ROW_RAW = 13;
    // What a dial does. Default: front = ISO, rear = shutter speed in S/M and exposure compensation in P/A.
    private static final String[] TURN_NAMES = {"默认", "光圈", "快门速度", "ISO", "曝光补偿", "切换胶片"};
    private static final int TURN_DEFAULT = 0, TURN_APERTURE = 1, TURN_SHUTTER = 2, TURN_ISO = 3, TURN_EV = 4, TURN_FILM = 5;
    private int frontDial, rearDial;
    /** RAW recording modes the camera offers (compress / uncompress) and the one chosen; the app's own shooting session
     *  did not inherit the camera menu's uncompressed setting, so it is set here. */
    private final List<String> rawModes = new ArrayList<String>();
    private String rawMode = "";
    /** Keys that toggle something ignore auto-repeat and a second press within this many ms. */
    private static final long TOGGLE_GAP_MS = 250;
    private long lastToggleTime;
    private int lastToggleKey;
    private static final String[] GRAIN_NAMES = {"关", "细", "适中", "强", "粗", "自动"};
    /** Grain setting that picks the level from the film's speed, like the real stock. */
    private static final int GRAIN_AUTO = 5;
    private static final int[] FILM_SPEEDS = {20, 25, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800,
            1000, 1600, 3000, 3200};
    private static final String FAVOURITES = "Favourites";
    /** These looks come from spektrafilm's film models; its licence asks for this credit wherever they are used. */
    private static final String SPEKTRAFILM = "Spektrafilm";
    private static final String SPEKTRAFILM_CREDIT = "源自 Andrea Volpato 的 spektrafilm   CC BY-SA 4.0";
    private static final String DEVELOP = "Develop";
    private static final String DEVELOP_CREDIT = "Develop 源自 Andrea Volpato 的 spektrafilm   CC BY-SA 4.0";
    private boolean menuOpen;
    private int menuRow = ROW_FILM;
    private final Set<String> favourites = new LinkedHashSet<String>();
    // After-shot develop effects; any of them makes a developed copy in FILMSIMC/DEV
    private boolean halation;
    private int grain;
    private boolean lightLeak;
    private boolean largeCopy;
    // Sony's D-Range Optimizer: 0 off, 1 auto, 2.. level 1..maxDro
    private int dro;
    private int maxDro = 5;
    private List<String> droModes = new ArrayList<String>();

    // White balance panel
    private static final String[] WB_ORDER = {"auto", "daylight", "shade", "cloudy-daylight", "incandescent",
            "warm-fluorescent", "fluorescent-coolwhite", "fluorescent-daywhite", "fluorescent-daylight", "flash", "color-temp"};
    private static final String WB_KELVIN = "color-temp";
    private final List<String> wbModes = new ArrayList<String>();
    private String wbMode = "auto";
    private int kelvin = 5500, minKelvin = 2500, maxKelvin = 9900;
    private String savedWb;
    private int savedKelvin;
    private int menuBrand;
    private int menuFilm;

    // Exposure state
    private String sceneMode = "";
    private List<String> supportedSceneModes = new ArrayList<String>();
    private List<Integer> isoValues = new ArrayList<Integer>();
    private int minEv, maxEv;
    private float evStep;
    private int shutterN, shutterD;
    /** F-number x100 from the lens; 0 with a manual lens, which doesn't report one. */
    private int aperture;
    private int autoIso;
    private int meterLevel = Integer.MIN_VALUE;

    // Focus magnifier
    private List<Integer> magLevels = new ArrayList<Integer>();
    private int magIndex = -1;
    private int magX, magY;

    // In-app playback
    /** Created only while reviewing photos: kept in the layout it stopped hidden overlays from clearing. */
    private OptimizedImageView playView;
    private RelativeLayout root;
    private boolean playback;
    private final List<SonyPhotoIndex.Entry> playFiles = new ArrayList<SonyPhotoIndex.Entry>();
    private PlaybackFiles copies;
    private PlaybackFiles.Target displayed;
    private PlaybackFiles.Confirmation confirmation;
    private int pendingShots;
    private boolean deleteRunning;
    private final Runnable slowDelete = new Runnable() {
        public void run() {
            if (deleteRunning && playback) {
                ui.deleteSlow = true;
                finder.invalidate();
            }
        }
    };
    private String displayedLabel;
    private int playIndex;
    private OptimizedImage playImage;
    private Map<String, String> shotFilms = new HashMap<String, String>();
    /** Shows the developed copy (halation, grain, leaks) over the original when one exists. */
    private ImageView devView;
    private Bitmap devBitmap;
    private boolean showDeveloped = true;
    /** The developed copy decoded by Sony's viewer, which shows full colour (the app's overlay is 16 levels per colour). */
    private OptimizedImage devImage;

    // Darkroom: trying films on photos already on the card, from playback
    /** The film being previewed on the photo on screen, or null for plain playback. */
    private FilmLibrary.Film darkFilm;
    /** A RAW shown from the preview stored inside it, with no darkroom film. */
    private boolean plainPreview;
    private FilmLibrary.Look darkLook;
    private boolean darkFromFavourites;
    private int darkStrength = 100;
    /** Fn in playback: a small Brand / Film / Strength menu for the darkroom. */
    private boolean darkMenuOpen;
    private int darkRow = 1, darkBrand, darkBrandFilm;
    private static final String[] DARK_ROWS = {"系列", "胶片", "强度"};
    /** The photo on screen: its real file (the JPEG when there is one, else the RAW), name and rotation. */
    private File playFile;
    private String playName = "";
    private int playOrientation = 1;
    private String playExif = "";
    private boolean playHasDev, playDevShown;
    private PreviewWorker previewWorker;
    /** Goes up whenever the photo or film on screen changes, so late previews are dropped. */
    private int previewGen;

    // Video: the camera is reopened in movie mode for recording, then back in photo mode afterwards.
    private MediaRecorder recorder;
    private boolean movieMode;
    private boolean recording;
    private boolean writingVideo;
    private boolean startWhenReady;
    private int recTime = -1;

    // Developed copies, made in the background after each shot
    private Developer developer;
    private int developing;
    private FilmLibrary.Film shotFilm;
    /** Newest files before the next shot. The camera's clock can't be trusted (it reads 1970), so new files are
     * the ones that weren't there before. */
    private File knownPhoto, knownJpeg;
    /** The saved film when it's one of the user's LUTs, which only exist once they've been loaded. */
    private String pendingFilmKey;
    private Thread customLoader;
    private long exitConfirmUntil;

    private FileWriter log;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        surfaceView = (SurfaceView) findViewById(R.id.surfaceView);
        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        surfaceHolder.addCallback(this);
        finder = (FinderView) findViewById(R.id.finder);
        ui = finder.ui;
        root = (RelativeLayout) findViewById(R.id.root);
        if (!body.supported || !body.allowsTarget(getAssets())) {
            blockCamera(body.supported ? "机型不匹配，请核对安装包，按 MENU 退出"
                    : "此机型暂不支持，请按 MENU 退出");
            return;
        }
        developer = new Developer(new File(new File(Environment.getExternalStorageDirectory(), "FILMSIMC"), "DEV"),
                new Developer.Listener() {
                    public boolean cameraBusy() {
                        return takingPicture || recording || writingVideo;
                    }

                    public void onStatus(final int queued) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                developing = queued;
                                refreshFilmBar();
                                if (playback) refreshPlayInfo();
                            }
                        });
                    }

                    public void onDone(final String source, final File result, final long millis) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                log("developed " + source + " -> " + result.getName() + " in " + millis + " ms: " + developer.lastTiming + " (" + developer.memNote + ")");
                                showMessage("已保存  " + result.getName() + "   " + (millis / 1000) + " 秒");
                                if (playback && !deleteRunning && confirmation == null) {
                                    copies = new PlaybackFiles(Environment.getExternalStorageDirectory());
                                    if (darkFilm == null) showPhoto();
                                    else {
                                        playHasDev = true;
                                        refreshPlayInfo();
                                    }
                                }
                            }
                        });
                    }

                    public void onFailed(final String source, final Throwable error) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                log("develop " + source + " failed: " + error);
                                showMessage("保存失败，请检查存储卡");
                            }
                        });
                    }
                });
        try {
            library = new FilmLibrary(getAssets());
        } catch (IOException e) {
            ui.message = "读取胶片失败，请按 MENU 退出";
            finder.invalidate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        pausing = false;
        focus.reset();
        notifyAppInfo();
        if (library == null) return;
        openLog();
        if (deleteRunning) {
            showMessage("请等待删除完成");
            return;
        }
        ui.message = "";
        ui.dismiss();
        menuOpen = false;
        pendingSelection = false;
        restorePrefs();
        File dcim = new File(Environment.getExternalStorageDirectory(), "DCIM");
        knownPhoto = newestPhoto(dcim);
        knownJpeg = newestJpeg(dcim);
        if (!openCamera()) return;
        startShooting();
        loadCustomLuts();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausing = true;
        if (developer != null) developer.cancel();
        handler.removeCallbacksAndMessages(null);
        pendingShots = 0;
        if (library != null) savePrefs();
        closePlayback(false);
        closeCamera();
        movieMode = false;
        writingVideo = false;
        takingPicture = false;
        log("exit");
        closeLog();
    }

    /** Settings that have to be (re)applied every time the camera is opened. */
    private void startShooting() {
        // Capabilities can differ in photo and movie mode.
        readCapabilities();
        if (savedWb != null && wbModes.contains(savedWb)) setWhiteBalance(savedWb, savedKelvin, false);
        applyRawMode();
        applyDro();
        applyModeDial();
        applyEvDial();
        if (!movieMode) focus.reopen(camera, a7ii);
        applyLook();
        refreshAll();
        handler.removeCallbacks(poll);
        handler.postDelayed(poll, 1000);
    }

    private void blockCamera(String reason) {
        handler.removeCallbacks(hideMessage);
        ui.dismiss();
        menuOpen = false;
        ui.visible = false;
        ui.message = reason;
        finder.invalidate();
    }

    // The original A7S must already be in JPEG-only mode. Never change the
    // user's recording format, and fail closed if the API cannot confirm it.
    private boolean jpegReady() {
        if (!body.jpegOnly) return true;
        try {
            Camera.Parameters current = camera.getNormalCamera().getParameters();
            String format = camera.createParametersModifier(current).getPictureStorageFormat();
            return CameraEx.ParametersModifier.PICTURE_STORAGE_FMT_JPEG.equals(format);
        } catch (Throwable t) {
            log("picture format unknown: " + t);
            return false;
        }
    }

    private boolean openCamera() {
        try {
            if (movieMode) {
                CameraEx.OpenOptions opts = new CameraEx.OpenOptions();
                opts.setRecordingMode(1);
                camera = CameraEx.open(0, opts);
            } else {
                camera = CameraEx.open(0, null);
            }
            if (!movieMode && !jpegReady()) {
                closeCamera();
                blockCamera("按 MENU 退出，设置为仅 JPEG 后重试");
                return false;
            }
            camera.setShutterListener(this);
            try {
                camera.setShutterSpeedChangeListener(new CameraEx.ShutterSpeedChangeListener() {
                    public void onShutterSpeedChange(final CameraEx.ShutterSpeedInfo info, CameraEx c) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                shutterN = info.currentShutterSpeed_n;
                                shutterD = info.currentShutterSpeed_d;
                                refreshExposureBar();
                            }
                        });
                    }
                });
            } catch (Throwable t) {
                log("shutter speed listener unavailable: " + t);
            }
            try {
                camera.setAutoISOSensitivityListener(new CameraEx.AutoISOSensitivityListener() {
                    public void onChanged(final int iso, CameraEx c) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                autoIso = iso;
                                refreshExposureBar();
                            }
                        });
                    }
                });
            } catch (Throwable t) {
                log("auto ISO listener unavailable: " + t);
            }
            try {
                camera.setProperExposureLevelCallback(new CameraEx.ProperExposureLevelCallback() {
                    public void onControlLevelNotify(final int level, CameraEx c) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                meterLevel = level;
                                refreshExposureBar();
                            }
                        });
                    }
                });
            } catch (Throwable t) {
                log("meter listener unavailable: " + t);
            }
            try {
                camera.setApertureChangeListener(new CameraEx.ApertureChangeListener() {
                    public void onApertureChange(final CameraEx.ApertureInfo info, CameraEx c) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                aperture = info.currentAperture;
                                refreshExposureBar();
                            }
                        });
                    }
                });
            } catch (Throwable t) {
                log("aperture listener failed: " + t);
            }
        } catch (Throwable t) {
            log("CameraEx.open failed: " + t);
            closeCamera();
            if (movieMode) {
                movieMode = false;
                showMessage("当前无法录像");
                return openCamera();
            }
            blockCamera("无法启动相机，请按 MENU 退出");
            return false;
        }
        if (movieMode && !openRecorder()) {
            movieMode = false;
            closeCamera();
            return openCamera();
        }
        if (surfaceReady) startPreview();
        return true;
    }

    private boolean openRecorder() {
        try {
            recorder = new MediaRecorder();
            recorder.setVideoSource(1);
            recorder.setOutputMedia(AvindexStore.getExternalMediaIds()[0]);
            recorder.setCamera(camera);
            recorder.setOnRecordListener(new MediaRecorder.OnRecordListener() {
                public void onStarted(final boolean ok, MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            recording = ok;
                            recTime = 0;
                            if (!ok) showMessage("无法开始录像");
                            log("recording started: " + ok);
                            refreshFilmBar();
                        }
                    });
                }

                public void onStopped(MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            recording = false;
                            log("recording stopped, last time " + recTime);
                            refreshFilmBar();
                            backToPhotosWhenWritten(0);
                        }
                    });
                }
            });
            recorder.setOnStreamWriteListener(new MediaRecorder.OnStreamWriteListener() {
                public void onStarted(MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            writingVideo = true;
                        }
                    });
                }

                public void onCompleted(MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            writingVideo = false;
                            refreshFilmBar();
                        }
                    });
                }
            });
            recorder.setOnRecTimeListener(new MediaRecorder.OnRecTimeListener() {
                public void onChanged(final int time, MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            recTime = time;
                            refreshFilmBar();
                        }
                    });
                }
            });
            recorder.setOnErrorListener(new MediaRecorder.OnErrorListener() {
                public void onError(final int code, MediaRecorder mr) {
                    runOnUiThread(new Runnable() {
                        public void run() {
                            log("recorder error " + code);
                            showMessage("录像出错  " + code);
                            recording = false;
                            refreshFilmBar();
                        }
                    });
                }
            });
            recorder.prepare();
            log("recorder prepared");
            return true;
        } catch (Throwable t) {
            log("recorder setup failed: " + t);
            showMessage("当前无法录像");
            releaseRecorder();
            return false;
        }
    }

    private void releaseRecorder() {
        if (recorder == null) return;
        if (recording) {
            try {
                recorder.stop();
            } catch (Throwable t) {
                log("recorder stop failed: " + t);
            }
            recording = false;
        }
        try {
            recorder.release();
        } catch (Throwable t) {
            log("recorder release failed: " + t);
        }
        recorder = null;
    }

    /** Reopens the camera in photo or movie mode, keeping the film look. */
    private void switchMode(boolean movie) {
        if (movie == movieMode && camera != null) return;
        if (!movieMode) focus.beforeClose(camera);
        closeCamera();
        movieMode = movie;
        if (openCamera()) startShooting();
        refreshFilmBar();
    }

    private void toggleRecording() {
        if (recording) {
            try {
                recorder.stop();
            } catch (Throwable t) {
                log("stop recording failed: " + t);
                showMessage("停止录像失败");
            }
            return;
        }
        if (resetFailed) {
            showMessage("调色未能复位，请按 MENU 退出");
            return;
        }
        if (takingPicture || writingVideo) {
            showMessage("正在保存，请稍候");
            return;
        }
        if (!movieMode) {
            showMessage("正在切换到录像模式");
            switchMode(true);
            if (!movieMode || resetFailed) return;
            startWhenReady = true;
            handler.postDelayed(startRecording, 1500);
            return;
        }
        startRecording.run();
    }

    private final Runnable startRecording = new Runnable() {
        public void run() {
            startWhenReady = false;
            if (recorder == null || recording || resetFailed) return;
            try {
                recorder.start();
            } catch (Throwable t) {
                log("start recording failed: " + t);
                showMessage("无法开始录像");
            }
        }
    };

    /** After a clip stops, wait for the file to finish writing, then go back to photo mode. */
    private void backToPhotosWhenWritten(final int waited) {
        handler.postDelayed(new Runnable() {
            public void run() {
                if (recording || startWhenReady) return;
                if (writingVideo && waited < 60) {
                    backToPhotosWhenWritten(waited + 1);
                    return;
                }
                if (movieMode) switchMode(false);
            }
        }, 500);
    }

    /** Undoes the look and hands the camera back (on exit, and while reviewing photos, like Sony's apps). */
    private void closeCamera() {
        halfPressed = autofocusStarted = false;
        if (camera == null) return;
        handler.removeCallbacks(poll);
        handler.removeCallbacks(startRecording);
        startWhenReady = false;
        releaseRecorder();
        stopMagnifier();
        clearLook();
        try {
            camera.getNormalCamera().stopPreview();
        } catch (Throwable t) {
            log("stopPreview failed: " + t);
        }
        try {
            camera.release();
        } catch (Throwable t) {
            log("release failed: " + t);
        }
        camera = null;
        gammaTouched = matrixTouched = resetFailed = liveAvailable = false;
    }

    // ---------------- capabilities ----------------

    @SuppressWarnings("rawtypes")
    private void readCapabilities() {
        log("==== Film Sim on " + body.model + " sdk " + Build.VERSION.SDK_INT);
        supportedSceneModes = new ArrayList<String>();
        isoValues.clear();
        magLevels.clear();
        droModes.clear();
        rawModes.clear();
        wbModes.clear();
        // Some older firmware omits the V3 capability queries. Only permit
        // guarded writes on upstream-tested models if a query is unavailable.
        boolean gamma = !body.experimental, matrix = !body.experimental;
        try {
            Camera.Parameters sup = camera.getSupportedParameters();
            CameraEx.ParametersModifier m = camera.createParametersModifier(sup);
            try {
                gamma = m.isExtendedGammaTableSupported();
            } catch (Throwable t) {
                log("gamma support unknown: " + t);
            }
            try {
                matrix = m.isRGBMatrixSupported();
            } catch (Throwable t) {
                log("matrix support unknown: " + t);
            }
            try {
                List<String> modes = sup.getSupportedSceneModes();
                if (modes != null) supportedSceneModes = modes;
            } catch (Throwable t) {
                log("scene modes unavailable: " + t);
            }
            try {
                readNumbers(m.getSupportedISOSensitivities(), isoValues, false);
            } catch (Throwable t) {
                log("ISO choices unavailable: " + t);
            }
            try {
                readNumbers(m.getSupportedPreviewMagnification(), magLevels, true);
            } catch (Throwable t) {
                log("magnifier unavailable: " + t);
            }
            try {
                List modes = m.getSupportedDROModes();
                if (modes != null) for (Object o : modes) droModes.add(o.toString());
                maxDro = Math.max(1, m.getMaxDROLevel());
                log("dro modes " + droModes + " max level " + maxDro);
            } catch (Throwable t) {
                log("dro capabilities failed: " + t);
            }
            if (!body.jpegOnly && !movieMode) {
                try {
                    List rm = m.getSupportedRawRecModes();
                    if (rm != null) for (Object o : rm) rawModes.add(o.toString());
                    CameraEx.ParametersModifier cur = camera.createParametersModifier(camera.getNormalCamera().getParameters());
                    log("raw rec modes " + rawModes + " current " + cur.getRawRecMode());
                } catch (Throwable t) {
                    log("raw rec modes failed: " + t);
                }
            }
            List<String> wb = sup.getSupportedWhiteBalance();
            for (String mode : WB_ORDER) {
                if (wb == null || wb.contains(mode)) wbModes.add(mode);
            }
            try {
                minKelvin = m.getMinColorTemperatureForWhiteBalance();
                maxKelvin = m.getMaxColorTemperatureForWhiteBalance();
            } catch (Throwable ignored) {
            }
            log("scene modes " + supportedSceneModes + " | iso " + isoValues + " | magnifier " + magLevels
                    + " | wb " + wb + " kelvin " + minKelvin + ".." + maxKelvin);
        } catch (Throwable t) {
            log("readCapabilities failed: " + t);
        }
        liveAvailable = gamma && matrix;
        if (!liveAvailable) showMessage("实时调色不可用，可在回放中试色");
        try {
            Camera.Parameters p = camera.getNormalCamera().getParameters();
            minEv = p.getMinExposureCompensation();
            maxEv = p.getMaxExposureCompensation();
            evStep = p.getExposureCompensationStep();
            log("ev " + minEv + ".." + maxEv + " step " + evStep);
        } catch (Throwable t) {
            log("ev range failed: " + t);
        }
    }

    private static void readNumbers(List<?> values, List<Integer> dest, boolean positive) {
        if (values == null) return;
        for (Object item : values) {
            try {
                int n = Integer.parseInt(String.valueOf(item));
                if (!positive || n > 0) dest.add(n);
            } catch (NumberFormatException ignored) {
                // Some firmware reports symbolic values in numeric lists.
            }
        }
        Collections.sort(dest);
    }

    // ---------------- film look ----------------

    /** Writes the current film (at the current strength) into the pipeline, or clears it. */
    private void applyLook() {
        if (camera == null || pausing || !liveAvailable) return;
        if (takingPicture) {
            handler.postDelayed(new Runnable() {
                public void run() {
                    applyLook();
                }
            }, 300);
            return;
        }
        if (film == null || bypass) {
            clearLook();
            return;
        }
        try {
            if (look == null) look = FilmLibrary.load(getAssets(), film);
        } catch (IOException invalid) {
            log("look data unavailable: " + invalid);
            bypass = true;
            clearLook();
            showMessage("无法应用这款胶片");
            refreshFilmBar();
            return;
        }
        try {
            double a = strength / 100.0;
            int[] g = new int[1024];
            for (int i = 0; i < 1024; i++) g[i] = (int) Math.round((1 - a) * i + a * look.gamma[i]);
            int[] mtx = new int[9];
            for (int i = 0; i < 9; i++) mtx[i] = (int) Math.round((1 - a) * IDENTITY[i] + a * look.matrix[i]);
            writeGamma(g);
            writeMatrix(mtx);
        } catch (Throwable t) {
            log("applyLook failed: " + t);
            liveAvailable = false;
            clearLook();
            if (!resetFailed) showMessage("实时调色失败，可在回放中试色");
            refreshFilmBar();
            refreshMenu();
        }
    }

    private void applyRawMode() {
        if (body.jpegOnly || camera == null || rawModes.isEmpty()) return;
        if (!rawModes.contains(rawMode)) {
            // first run: uncompressed if the camera offers it
            rawMode = rawModes.contains(CameraEx.ParametersModifier.RAW_REC_MODE_UNCOMPRESS)
                    ? CameraEx.ParametersModifier.RAW_REC_MODE_UNCOMPRESS : rawModes.get(0);
        }
        try {
            Camera.Parameters p = camera.createEmptyParameters();
            camera.createParametersModifier(p).setRawRecMode(rawMode);
            camera.getNormalCamera().setParameters(p);
            log("raw rec mode set to " + rawMode);
        } catch (Throwable t) {
            log("setRawRecMode failed: " + t);
        }
    }

    private static String rawLabel(String mode) {
        return CameraEx.ParametersModifier.RAW_REC_MODE_UNCOMPRESS.equals(mode) ? "未压缩"
                : CameraEx.ParametersModifier.RAW_REC_MODE_COMPRESS.equals(mode) ? "压缩" : mode;
    }

    private void clearLook() {
        if (camera == null) return;
        if (gammaTouched) {
            try {
                camera.setExtendedGammaTable(null);
                gammaTouched = false;
            } catch (Throwable t) {
                log("clear gamma failed: " + t);
            }
        }
        if (matrixTouched) {
            try {
                writeMatrix(IDENTITY);
                matrixTouched = false;
            } catch (Throwable t) {
                log("clear matrix failed: " + t);
            }
        }
        resetFailed = gammaTouched || matrixTouched;
        if (resetFailed) {
            // Do not claim a clean original or start a new recording after
            // a failed rollback. Closing the camera retries the reset.
            liveAvailable = false;
            showMessage("调色未能复位，请按 MENU 退出");
        }
    }

    private void writeGamma(int[] g) {
        byte[] buf = new byte[2048];
        for (int i = 0; i < 1024; i++) {
            buf[2 * i] = (byte) (g[i] & 0xff);
            buf[2 * i + 1] = (byte) ((g[i] >> 8) & 0xff);
        }
        CameraEx.GammaTable table = camera.createGammaTable();
        try {
            table.setPictureEffectGammaForceOff(true);
            table.write(new ByteArrayInputStream(buf));
            gammaTouched = true;
            camera.setExtendedGammaTable(table);
        } finally {
            table.release();
        }
    }

    private void writeMatrix(int[] mtx) {
        Camera.Parameters p = camera.createEmptyParameters();
        camera.createParametersModifier(p).setRGBMatrix(mtx);
        matrixTouched = true;
        camera.getNormalCamera().setParameters(p);
    }

    private static String displayFilm(FilmLibrary.Film f) {
        if (f == null) return "关闭";
        return f.external == null ? FilmNames.film(f.name) : f.name;
    }

    private static String credit(FilmLibrary.Film f) {
        if (f == null) return "";
        return SPEKTRAFILM.equals(f.brand) ? SPEKTRAFILM_CREDIT : DEVELOP.equals(f.brand) ? DEVELOP_CREDIT : "";
    }

    private void selectFilm(FilmLibrary.Film f) {
        if (f == film && !bypass) return;
        film = f;
        look = null;
        bypass = false;
        applyLook();
        refreshFilmBar();
        if (f != null && SPEKTRAFILM.equals(f.brand) && !menuOpen) {
            showMessage(SPEKTRAFILM_CREDIT);
        } else if (f != null && DEVELOP.equals(f.brand) && !menuOpen) {
            showMessage(DEVELOP_CREDIT);
        } else if (f != null && !menuOpen && liveAvailable && f.name.contains("800T")) {
            showMessage("夜景可试白炽灯或 3200 K，按 Fn 调整");
        }
    }

    /** The first three wheel positions are NC, CC and NN, even with card LUTs. */
    private void stepFilm(int dir) {
        FilmLibrary.Film next = library.step(film, dir);
        if (next != null) selectFilm(next);
    }

    private void cycleStrength() {
        int i = 0;
        for (int k = 0; k < STRENGTHS.length; k++) if (STRENGTHS[k] == strength) i = k;
        strength = STRENGTHS[(i + 1) % STRENGTHS.length];
        applyLook();
        refreshFilmBar();
        if (liveAvailable) showMessage("胶片强度  " + strength + "%");
    }

    // ---------------- picker ----------------

    private static String favKey(FilmLibrary.Film f) {
        return f.brand + "|" + f.name;
    }

    private boolean isFavourite(FilmLibrary.Film f) {
        return f != null && favourites.contains(favKey(f));
    }

    /** Favourites and card LUTs follow Fujifilm, Hasselblad, Leica and Ricoh. */
    private List<String> menuBrands() {
        List<String> out = new ArrayList<String>(library.brands());
        if (!favourites.isEmpty() && !menuFilms(FAVOURITES).isEmpty())
            out.add(Math.min(FilmLibrary.FRONT_SERIES, out.size()), FAVOURITES);
        return out;
    }

    private List<FilmLibrary.Film> menuFilms(String brand) {
        if (!FAVOURITES.equals(brand)) return library.byBrand(brand);
        List<FilmLibrary.Film> out = new ArrayList<FilmLibrary.Film>();
        for (FilmLibrary.Film f : library.all()) {
            if (isFavourite(f)) out.add(f);
        }
        return out;
    }

    private void openMenu(int row) {
        menuOpen = true;
        menuRow = row;
        if (!movieMode && !takingPicture) focus.refresh(camera, a7ii);
        List<String> brands = menuBrands();
        menuBrand = film != null ? Math.max(0, brands.indexOf(film.brand)) : 0;
        List<FilmLibrary.Film> list = menuFilms(brands.get(menuBrand));
        menuFilm = film == null ? -1 : list.indexOf(film);
        refreshMenu();
    }

    private void closeMenu() {
        if (!menuOpen) return;
        // A quick Fn / half-press must keep the last selection, even within the 250 ms debounce.
        applyPendingSelection();
        menuOpen = false;
        refreshMenu();
    }

    private void menuMove(int dir) {
        menuRow = (menuRow + dir + MENU_ROWS.length) % MENU_ROWS.length;
        if (menuRow == ROW_FOCUS && !movieMode && !takingPicture) focus.refresh(camera, a7ii);
        refreshMenu();
    }

    /** Left/right or the wheel: change the value on the highlighted row. */
    private void menuChange(int dir) {
        List<String> brands = menuBrands();
        switch (menuRow) {
            case ROW_BRAND:
                menuBrand = (menuBrand + dir + brands.size()) % brands.size();
                menuFilm = 0;
                scheduleMenuFilm();
                break;
            case ROW_FILM: {
                List<FilmLibrary.Film> list = menuFilms(brands.get(Math.min(menuBrand, brands.size() - 1)));
                if (!list.isEmpty()) {
                    menuFilm = menuFilm < 0 ? (dir > 0 ? 0 : list.size() - 1)
                            : (menuFilm + dir + list.size()) % list.size();
                    scheduleMenuFilm();
                }
                break;
            }
            case ROW_STRENGTH:
                strength = Math.max(0, Math.min(100, strength + dir * 5));
                applyLook();
                refreshFilmBar();
                break;
            case ROW_FOCUS:
                if (movieMode || recording || writingVideo) showMessage("请在拍照模式切换对焦");
                else if (takingPicture || halfPressed) showMessage("请松开快门再切换");
                else {
                    stopMagnifier();
                    String error = focus.step(camera, a7ii, dir);
                    if (error != null) showMessage(error);
                    else ui.message = "";
                }
                break;
            case ROW_WB:
                if (!wbModes.isEmpty()) {
                    int i = Math.max(0, wbModes.indexOf(wbMode));
                    i = (i + dir + wbModes.size()) % wbModes.size();
                    setWhiteBalance(wbModes.get(i), kelvin, true);
                }
                break;
            case ROW_KELVIN:
                if (wbModes.contains(WB_KELVIN)) setWhiteBalance(WB_KELVIN, kelvin + dir * 100, true);
                break;
            case ROW_DRO:
                if (!droModes.isEmpty()) {
                    int count = maxDro + 2;
                    dro = (dro + dir + count) % count;
                    applyDro();
                }
                break;
            case ROW_HALATION:
                halation = !halation;
                developHint();
                break;
            case ROW_GRAIN:
                grain = (grain + dir + GRAIN_NAMES.length) % GRAIN_NAMES.length;
                developHint();
                break;
            case ROW_LEAK:
                lightLeak = !lightLeak;
                developHint();
                break;
            case ROW_SIZE:
                largeCopy = !largeCopy;
                showMessage(largeCopy ? "大尺寸保存约需 1 至 2 分钟" : "小尺寸保存更快");
                break;
            case ROW_FRONT:
                frontDial = (frontDial + dir + TURN_NAMES.length) % TURN_NAMES.length;
                break;
            case ROW_REAR:
                rearDial = (rearDial + dir + TURN_NAMES.length) % TURN_NAMES.length;
                break;
            case ROW_RAW:
                if (!rawModes.isEmpty()) {
                    int i = Math.max(0, rawModes.indexOf(rawMode));
                    rawMode = rawModes.get((i + dir + rawModes.size()) % rawModes.size());
                    applyRawMode();
                }
                break;
        }
        refreshMenu();
    }

    /** Reads the user's own LUTs from the LUTS folder, converting new ones in the background. */
    private void loadCustomLuts() {
        if (customLoader != null && customLoader.isAlive()) return;
        final File card = Environment.getExternalStorageDirectory();
        customLoader = new Thread(new Runnable() {
            public void run() {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                final List<FilmLibrary.Film> custom = new CustomLuts(card).load(new CustomLuts.Listener() {
                    public void onConverting(final int index, final int total, final String name) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                showMessage("转换 LUT  " + index + "/" + total + "    " + name);
                            }
                        });
                    }

                    public void onFailed(final String name, final String reason) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                log("custom LUT " + name + " failed: " + reason);
                                showMessage("无法载入 LUT  " + name);
                            }
                        });
                    }
                });
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (pausing) return;
                        // Inserting a LUT group must not shift an open menu onto the next brand.
                        List<String> before = menuBrands();
                        String group = menuOpen ? before.get(Math.min(menuBrand, before.size() - 1)) : null;
                        String darkGroup = darkMenuOpen ? before.get(Math.min(darkBrand, before.size() - 1)) : null;
                        FilmLibrary.Film picked = null;
                        if (group != null && menuFilm >= 0) {
                            List<FilmLibrary.Film> rows = menuFilms(group);
                            if (menuFilm < rows.size()) picked = rows.get(menuFilm);
                        }
                        library.setCustom(custom);
                        if (film != null && film.external != null) {
                            FilmLibrary.Film reloaded = library.find(film.file);
                            if (reloaded != null) film = reloaded;
                        }
                        if (group != null) {
                            menuBrand = Math.max(0, menuBrands().indexOf(group));
                            if (picked != null) menuFilm = menuFilms(group).indexOf(library.find(picked.file));
                        }
                        if (darkGroup != null) {
                            darkBrand = Math.max(0, menuBrands().indexOf(darkGroup));
                            if (darkFilm != null) darkBrandFilm = Math.max(0, menuFilms(darkGroup).indexOf(library.find(darkFilm.file)));
                            refreshDarkMenu();
                        }
                        if (!custom.isEmpty()) log("loaded " + custom.size() + " custom LUTs");
                        if (pendingFilmKey != null) {
                            FilmLibrary.Film f = library.find(pendingFilmKey);
                            pendingFilmKey = null;
                            if (f != null && film == null && !pendingSelection && !menuOpen && !playback)
                                selectFilm(f);
                        }
                        refreshMenu();
                        refreshFilmBar();
                    }
                });
            }
        }, "custom-luts");
        customLoader.start();
    }

    /**
     * The grain level to use for a film. Auto reads the film's speed from its name (Portra 160, Tri-X 400,
     * Delta 3200...): slow films get fine grain, fast ones coarse. Films with no speed in the name get Medium.
     */
    private int grainFor(FilmLibrary.Film f) {
        if (grain != GRAIN_AUTO) return grain;
        int speed = 0;
        if (f != null) {
            String name = f.name;
            int i = 0;
            while (i < name.length()) {
                if (!Character.isDigit(name.charAt(i))) {
                    i++;
                    continue;
                }
                int j = i;
                while (j < name.length() && Character.isDigit(name.charAt(j))) j++;
                if (j - i <= 4) {
                    int v = Integer.parseInt(name.substring(i, j));
                    for (int known : FILM_SPEEDS) {
                        if (v == known) speed = Math.max(speed, v);
                    }
                }
                i = j;
            }
        }
        if (speed == 0) return 2;
        return speed <= 100 ? 1 : speed <= 400 ? 2 : speed <= 800 ? 3 : 4;
    }

    private boolean developOn() {
        return halation || grain > 0 || lightLeak;
    }

    private void developHint() {
        if (developOn()) showMessage("拍摄后会另存一张");
        refreshFilmBar();
    }

    /** C2 in the menu: add or remove the highlighted film from Favourites. */
    private void toggleFavourite() {
        List<String> brands = menuBrands();
        String brand = brands.get(Math.min(menuBrand, brands.size() - 1));
        List<FilmLibrary.Film> list = menuFilms(brand);
        if (list.isEmpty() || menuFilm < 0) {
            showMessage("请先选择胶片");
            return;
        }
        FilmLibrary.Film f = list.get(Math.min(menuFilm, list.size() - 1));
        boolean wasEmpty = favourites.isEmpty();
        if (!favourites.remove(favKey(f))) favourites.add(favKey(f));
        showMessage((isFavourite(f) ? "已收藏  " : "已取消收藏  ") + displayFilm(f));
        // keep the same brand and film highlighted as the Favourites entry appears or disappears
        List<String> now = menuBrands();
        menuBrand = Math.max(0, now.indexOf(brand));
        if (FAVOURITES.equals(brand)) {
            if (!now.contains(FAVOURITES)) {
                menuBrand = Math.max(0, now.indexOf(f.brand));
                menuFilm = Math.max(0, library.byBrand(f.brand).indexOf(f));
            } else {
                List<FilmLibrary.Film> remaining = menuFilms(FAVOURITES);
                menuFilm = Math.min(menuFilm, remaining.size() - 1);
                if (menuFilm >= 0) selectFilm(remaining.get(menuFilm));
            }
        } else if (wasEmpty != favourites.isEmpty()) {
            menuBrand = Math.max(0, now.indexOf(brand));
        }
        savePrefs();
        refreshMenu();
    }

    /** Applies the highlighted film after a short pause, so scrolling quickly doesn't flood the pipeline. */
    private void scheduleMenuFilm() {
        pendingSelection = true;
        handler.removeCallbacks(menuApply);
        handler.postDelayed(menuApply, 250);
    }

    private final Runnable menuApply = new Runnable() {
        public void run() { applyPendingSelection(); }
    };

    private void applyPendingSelection() {
        if (!pendingSelection || !menuOpen) return;
        handler.removeCallbacks(menuApply);
        pendingSelection = false;
        List<String> brands = menuBrands();
        List<FilmLibrary.Film> list = menuFilms(brands.get(Math.min(menuBrand, brands.size() - 1)));
        if (menuFilm >= 0 && menuFilm < list.size()) {
            selectFilm(list.get(menuFilm));
            refreshMenu();
        }
    }

    private static String fitLabel(FilmLibrary.Film f) {
        if (f == null) return "";
        return f.designed() ? "直接调色" : f.stars() == 3 ? "拟合度高" : f.stars() == 2 ? "拟合度中" : "拟合度低";
    }

    private void refreshMenu() {
        if (playback) return;
        if (!menuOpen) {
            if (ui.labels != null) { ui.dismiss(); repaintSoon(); }
            return;
        }
        List<String> brands = menuBrands();
        menuBrand = Math.min(menuBrand, brands.size() - 1);
        String brand = brands.get(menuBrand);
        List<FilmLibrary.Film> list = menuFilms(brand);
        menuFilm = Math.min(menuFilm, list.size() - 1);
        FilmLibrary.Film cur = menuFilm < 0 ? null : list.get(menuFilm);
        String[] values = {
            FilmNames.brand(brand),
            displayFilm(cur),
            strength + "%",
            movieMode ? "仅拍照" : focus.label(),
            wbModes.isEmpty() ? "不可用" : wbLabel(wbMode, kelvin),
            !wbModes.contains(WB_KELVIN) ? "不可用" : WB_KELVIN.equals(wbMode) ? kelvin + " K" : "转动转盘启用",
            droLabel(),
            halation ? "开" : "关",
            grain == GRAIN_AUTO ? "自动    " + GRAIN_NAMES[grainFor(film)] : GRAIN_NAMES[grain],
            lightLeak ? "开    每张随机" : "关",
            largeCopy ? "大    JPEG 原宽 1/2" : "小    JPEG 原宽 1/4",
            frontDial == TURN_DEFAULT ? "默认    ISO" : TURN_NAMES[frontDial],
            rearDial == TURN_DEFAULT ? "默认    S/M 快门    P/A 曝光补偿" : TURN_NAMES[rearDial],
            body.jpegOnly ? "仅 JPEG" : rawModes.isEmpty() ? "不可用" : rawLabel(rawMode.length() > 0 ? rawMode : rawModes.get(0))
        };
        String[] notes = new String[MENU_ROWS.length];
        notes[0] = (menuBrand + 1) + "/" + brands.size();
        notes[1] = (menuFilm < 0 ? "-" : String.valueOf(menuFilm + 1)) + "/" + list.size();
        notes[2] = !liveAvailable ? "仅回放试色" : cur == null ? ""
                : menuRow == ROW_STRENGTH ? fitLabel(cur)
                : body.compact ? "" : bypass && cur == film ? "C1 恢复" : "C1 对比";
        String keys = "上下选项    左右调整";
        if (menuRow <= ROW_FILM && cur != null) {
            String favKey = body.compact ? "中心键" : "C2 ";
            String fav = favKey + (isFavourite(cur) ? "取消收藏" : "收藏");
            if (menuRow == ROW_FILM) keys = "左右换胶片    " + fav + "    删除键关闭胶片";
            else if (!body.compact) keys += "    " + fav;
        }
        if (menuRow == ROW_STRENGTH) keys += "    每次 5%";
        if (menuRow == ROW_FOCUS) keys = movieMode ? "请切换到拍照模式" : focus.hint();
        if (menuRow == ROW_KELVIN && wbModes.contains(WB_KELVIN)) keys += "    每次 100 K";
        if (menuRow >= ROW_HALATION && menuRow <= ROW_SIZE) keys = "开启后会另存一张";
        if (menuRow == ROW_GRAIN && grain == GRAIN_AUTO) keys = "按胶片感光度自动选择颗粒";
        ui.menu(MENU_ROWS, values, notes, menuRow, strength, keys + (body.compact ? "    MENU 收起" : "    Fn 收起"), credit(cur));
        finder.invalidate();
    }

    // ---------------- white balance ----------------

    private void setWhiteBalance(String mode, int k, boolean remember) {
        if (camera == null) return;
        try {
            Camera.Parameters p = camera.createEmptyParameters();
            p.setWhiteBalance(mode);
            if (WB_KELVIN.equals(mode)) {
                k = Math.max(minKelvin, Math.min(maxKelvin, k));
                camera.createParametersModifier(p).setColorTemperatureForWhiteBalance(k);
            }
            camera.getNormalCamera().setParameters(p);
            wbMode = mode;
            if (WB_KELVIN.equals(mode)) kelvin = k;
            if (remember) {
                savedWb = mode;
                savedKelvin = kelvin;
            }
        } catch (Throwable t) {
            log("setWhiteBalance " + mode + " failed: " + t);
            showMessage("无法设置白平衡");
        }
        refreshExposureBar();
        refreshMenu();
    }

    private void applyDro() {
        if (camera == null || droModes.isEmpty()) return;
        try {
            Camera.Parameters p = camera.createEmptyParameters();
            CameraEx.ParametersModifier m = camera.createParametersModifier(p);
            if (dro == 0) {
                m.setDROMode(CameraEx.ParametersModifier.DRO_MODE_OFF);
            } else if (dro == 1 && droModes.contains(CameraEx.ParametersModifier.DRO_MODE_AUTO)) {
                m.setDROMode(CameraEx.ParametersModifier.DRO_MODE_AUTO);
            } else {
                m.setDROMode(CameraEx.ParametersModifier.DRO_MODE_ON);
                m.setDROLevel(Math.max(1, Math.min(maxDro, dro - 1)));
            }
            camera.getNormalCamera().setParameters(p);
        } catch (Throwable t) {
            log("applyDro failed: " + t);
            showMessage("无法调整动态范围");
        }
    }

    private String droLabel() {
        if (droModes.isEmpty()) return "不可用";
        return dro == 0 ? "关" : dro == 1 ? "自动" : "等级 " + (dro - 1);
    }

    private static String wbLabel(String mode, int k) {
        if ("auto".equals(mode)) return "自动";
        if ("daylight".equals(mode)) return "日光";
        if ("shade".equals(mode)) return "阴影";
        if ("cloudy-daylight".equals(mode)) return "阴天";
        if ("incandescent".equals(mode)) return "白炽灯";
        if ("warm-fluorescent".equals(mode)) return "荧光灯 暖白";
        if ("fluorescent-coolwhite".equals(mode)) return "荧光灯 冷白";
        if ("fluorescent-daywhite".equals(mode)) return "荧光灯 昼白";
        if ("fluorescent-daylight".equals(mode)) return "荧光灯 日光";
        if ("flash".equals(mode)) return "闪光灯";
        if (WB_KELVIN.equals(mode)) return k + " K";
        return "自定义";
    }

    // ---------------- exposure ----------------

    private void applyModeDial() {
        try {
            KeyStatus ks = ScalarInput.getKeyStatus(ScalarInput.ISV_KEY_MODE_DIAL);
            if (ks == null || ks.valid != 1) return;
            String mode = null;
            switch (ks.status) {
                case DIAL_P: mode = "program-auto"; break;
                case DIAL_S: mode = "shutter-speed"; break;
                case DIAL_A: mode = "aperture-priority"; break;
                case DIAL_M: mode = "manual-exposure"; break;
                case DIAL_AUTO:
                case DIAL_SUPERIOR_AUTO: mode = supportedSceneModes.contains("auto") ? "auto" : "program-auto"; break;
            }
            if (mode == null) {
                showMessage("请将模式拨盘转到 P、A、S 或 M");
                return;
            }
            if (!supportedSceneModes.isEmpty() && !supportedSceneModes.contains(mode)) {
                log("scene mode " + mode + " not supported");
                return;
            }
            Camera.Parameters p = camera.createEmptyParameters();
            p.setSceneMode(mode);
            camera.getNormalCamera().setParameters(p);
            log("mode dial " + ks.status + " -> " + mode);
        } catch (Throwable t) {
            log("applyModeDial failed: " + t);
        }
        readExposure();
    }

    private void applyEvDial() {
        try {
            KeyStatus ks = ScalarInput.getKeyStatus(EV_DIAL);
            if (ks == null || ks.valid != 1) return;
            int pos = ks.status;
            if ((pos & 512) == 512) pos = -(pos - 512);
            setEvIndex(pos);
        } catch (Throwable t) {
            log("applyEvDial failed: " + t);
        }
    }

    private void setEvIndex(int index) {
        index = Math.max(minEv, Math.min(maxEv, index));
        try {
            Camera.Parameters p = camera.createEmptyParameters();
            p.setExposureCompensation(index);
            camera.getNormalCamera().setParameters(p);
        } catch (Throwable t) {
            log("setExposureCompensation failed: " + t);
        }
        readExposure();
    }

    private void stepEv(int dir) {
        try {
            setEvIndex(camera.getNormalCamera().getParameters().getExposureCompensation() + dir);
        } catch (Throwable t) {
            log("stepEv failed: " + t);
        }
    }

    private void stepShutter(int dir) {
        try {
            if (dir > 0) camera.incrementShutterSpeed();
            else camera.decrementShutterSpeed();
        } catch (Throwable t) {
            log("shutter step failed: " + t);
        }
        handler.postDelayed(new Runnable() {
            public void run() {
                readExposure();
            }
        }, 100);
    }

    private void stepAperture(int dir) {
        if (aperture <= 0) {
            showMessage("请在镜头上调整光圈");
            return;
        }
        try {
            if (dir > 0) camera.incrementAperture();
            else camera.decrementAperture();
        } catch (Throwable t) {
            log("aperture step failed: " + t);
        }
        handler.postDelayed(new Runnable() {
            public void run() {
                readExposure();
            }
        }, 100);
    }

    /** A front or rear dial click, doing whatever that dial is set to in the menu. */
    private void turnDial(int action, int dir, boolean rear) {
        switch (action) {
            case TURN_APERTURE:
                stepAperture(dir);
                break;
            case TURN_SHUTTER:
                stepShutter(dir);
                break;
            case TURN_ISO:
                stepIso(dir);
                break;
            case TURN_EV:
                stepEv(dir);
                break;
            case TURN_FILM:
                if (menuOpen) menuChange(dir);
                else stepFilm(dir);
                break;
            default:
                if (!rear) stepIso(dir);
                else if (shutterControlsShutter()) stepShutter(dir);
                else stepEv(dir);
        }
    }

    private void stepIso(int dir) {
        if (isoValues.isEmpty()) return;
        try {
            int cur = camera.createParametersModifier(camera.getNormalCamera().getParameters()).getISOSensitivity();
            int i = isoValues.indexOf(cur);
            if (i < 0) {
                i = 0;
                while (i < isoValues.size() - 1 && isoValues.get(i) < cur) i++;
            }
            i = Math.max(0, Math.min(isoValues.size() - 1, i + dir));
            Camera.Parameters p = camera.createEmptyParameters();
            camera.createParametersModifier(p).setISOSensitivity(isoValues.get(i));
            camera.getNormalCamera().setParameters(p);
        } catch (Throwable t) {
            log("stepIso failed: " + t);
        }
        readExposure();
    }

    private boolean shutterControlsShutter() {
        return "shutter-speed".equals(sceneMode) || "manual-exposure".equals(sceneMode);
    }

    private int iso;
    private int evIndex;

    @SuppressWarnings("unchecked")
    private void readExposure() {
        if (camera == null || takingPicture) return;
        try {
            Camera.Parameters p = camera.getNormalCamera().getParameters();
            CameraEx.ParametersModifier m = camera.createParametersModifier(p);
            if (!movieMode && focus.observe(camera, p) && menuOpen) refreshMenu();
            sceneMode = p.getSceneMode() == null ? "" : p.getSceneMode();
            iso = m.getISOSensitivity();
            evIndex = p.getExposureCompensation();
            if (p.getWhiteBalance() != null) wbMode = p.getWhiteBalance();
            try {
                int k = m.getColorTemperatureForWhiteBalance();
                if (k > 0) kelvin = k;
            } catch (Throwable ignored) {
            }
            try {
                aperture = m.getAperture();
            } catch (Throwable ignored) {
            }
            Pair<Integer, Integer> ss = m.getShutterSpeed();
            if (ss != null) {
                shutterN = ss.first;
                shutterD = ss.second;
            }
            if ("manual-exposure".equals(sceneMode)) camera.getProperExposureLevel();
        } catch (Throwable t) {
            log("readExposure failed: " + t);
        }
        refreshExposureBar();
    }

    private final Runnable poll = new Runnable() {
        public void run() {
            readExposure();
            handler.postDelayed(this, 1000);
        }
    };

    // ---------------- focus magnifier ----------------

    private void cycleMagnifier() {
        if (magLevels.isEmpty()) {
            showMessage("当前无法放大对焦");
            return;
        }
        magIndex++;
        if (magIndex >= magLevels.size()) {
            stopMagnifier();
        } else {
            moveMagnifier(0, 0);
        }
        refreshExposureBar();
    }

    private void moveMagnifier(int dx, int dy) {
        magX = Math.max(-MAG_LIMIT, Math.min(MAG_LIMIT, magX + dx));
        magY = Math.max(-MAG_LIMIT, Math.min(MAG_LIMIT, magY + dy));
        try {
            camera.setPreviewMagnification(magLevels.get(magIndex), new Pair<Integer, Integer>(magX, magY));
        } catch (Throwable t) {
            log("magnifier failed: " + t);
            showMessage("对焦放大失败");
            magIndex = -1;
        }
    }

    private void stopMagnifier() {
        if (magIndex < 0) return;
        magIndex = -1;
        magX = magY = 0;
        try {
            camera.stopPreviewMagnification();
        } catch (Throwable t) {
            log("stop magnifier failed: " + t);
        }
        refreshExposureBar();
    }

    // ---------------- capture ----------------

    private void shoot() {
        if (camera == null || takingPicture) return;
        if (resetFailed || !jpegReady()) {
            showMessage(resetFailed ? "调色未能复位，请按 MENU 退出" : "按 MENU 退出，设置为仅 JPEG 后重试");
            return;
        }
        stopMagnifier();
        takingPicture = true;
        try {
            camera.burstableTakePicture();
        } catch (Throwable t) {
            takingPicture = false;
            log("burstableTakePicture failed: " + t);
        }
    }

    /** The exposure is finished: end the burst after one frame. */
    public void onShutter(int status, CameraEx cameraEx) {
        try {
            cameraEx.cancelTakePicture();
        } catch (Throwable t) {
            log("cancelTakePicture failed: " + t);
        }
        shotFilm = !liveAvailable || bypass ? null : film;
        final String label = shotFilm == null ? "原色" : FilmNames.brand(shotFilm.brand) + " " + displayFilm(shotFilm) + " " + strength + "%";
        final long shotTime = System.currentTimeMillis();
        runOnUiThread(new Runnable() {
            public void run() {
                takingPicture = false;
                pendingShots++;
                handler.postDelayed(new Runnable() {
                    public void run() {
                        recordShot(label, shotTime);
                    }
                }, 3000);
            }
        });
    }

    /** Appends "photo file, film, time" to FILMSIMC/SHOTS.TXT once the photo has been written. */
    private void recordShot(String label, long shotTime) {
        if (takingPicture) {
            final String l = label;
            final long t = shotTime;
            handler.postDelayed(new Runnable() {
                public void run() {
                    recordShot(l, t);
                }
            }, 1000);
            return;
        }
        if (pendingShots > 0) pendingShots--;
        File dcim = new File(Environment.getExternalStorageDirectory(), "DCIM");
        File newest = newestPhoto(dcim);
        boolean newPhoto = newest != null && !newest.equals(knownPhoto);
        String name = newPhoto ? newest.getName() : "?";
        knownPhoto = newest;
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "FILMSIMC");
            dir.mkdirs();
            FileWriter w = new FileWriter(new File(dir, "SHOTS.TXT"), true);
            try {
                w.write(name + "\t" + label + "\t" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(shotTime))
                        + (newPhoto ? "\t" + PlaybackFiles.stamp(newest) : "") + "\n");
            } finally {
                w.close();
            }
        } catch (IOException e) {
            log("shot log failed: " + e);
        }
        if (playback && newPhoto) {
            shotFilms = readShotLog();
            if (newest.equals(playFile)) showPhoto();
        }
        if (!developOn()) knownJpeg = newestJpeg(dcim);
        if (developOn()) {
            File jpeg = newestJpeg(dcim);
            boolean fresh = jpeg != null && !jpeg.equals(knownJpeg);
            knownJpeg = jpeg;
            // RAW only: develop the 1616 px preview stored inside the RAW file instead
            File source = fresh ? jpeg : newPhoto && newest.getName().toUpperCase().endsWith(".ARW") ? newest : null;
            if (source != null) {
                Develop.Options opt = new Develop.Options();
                opt.halation = halation;
                opt.grain = grainFor(shotFilm);
                opt.lightLeak = lightLeak;
                opt.sample = !fresh ? 1 : largeCopy ? 2 : 4;
                opt.monochrome = shotFilm != null && "Black & white".equals(shotFilm.type);
                opt.seed = source.getName().hashCode() * 31L + shotTime;
                if (developer.addCopy(source, opt, label) == null) showMessage("已达保存上限");
            } else {
                showMessage("未找到新照片");
            }
        }
    }

    private static File newestJpeg(File dcim) {
        File best = null;
        File[] dirs = dcim.listFiles();
        if (dirs == null) return null;
        for (File d : dirs) {
            File[] files = d.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (f.getName().toUpperCase().endsWith(".JPG") && (best == null || f.lastModified() > best.lastModified())) best = f;
            }
        }
        return best;
    }

    private static File newestPhoto(File dcim) {
        File best = null;
        File[] dirs = dcim.listFiles();
        if (dirs == null) return null;
        for (File d : dirs) {
            File[] files = d.listFiles();
            if (files == null) continue;
            for (File f : files) {
                String n = f.getName().toUpperCase();
                if ((n.endsWith(".JPG") || n.endsWith(".ARW")) && (best == null || f.lastModified() > best.lastModified())) {
                    best = f;
                }
            }
        }
        return best;
    }

    // ---------------- playback ----------------

    private void openPlayback() {
        if (movieMode) {
            switchMode(false);
            if (camera == null) return;
        }
        if (takingPicture) {
            showMessage("正在保存照片，请稍候");
            return;
        }
        loadIndex();
        if (playFiles.isEmpty()) {
            showMessage("存储卡中没有照片");
            return;
        }
        closeMenu();
        focus.beforeClose(camera);
        closeCamera();
        shotFilms = readShotLog();
        copies = new PlaybackFiles(Environment.getExternalStorageDirectory());
        showDeveloped = true;
        playback = true;
        playIndex = 0;
        darkFilm = null;
        darkLook = null;
        darkMenuOpen = false;
        surfaceView.setVisibility(View.GONE);
        ui.playback = true;
        ui.dismiss();
        setOverlayColour(true);
        playView = new OptimizedImageView(this);
        // just above the live view surface, below the info line
        root.addView(playView, 1, new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        devView = new ImageView(this);
        devView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        devView.setBackgroundColor(0xFF000000);
        devView.setVisibility(View.GONE);
        root.addView(devView, 2, new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        showPhoto();
    }

    /** Leaves playback; with reopen, takes the camera back and restores the film look. */
    private void closePlayback(boolean reopen) {
        if (!playback) return;
        playback = false;
        dismissDelete();
        displayed = null;
        copies = null;
        playFiles.clear();
        previewGen++;
        if (previewWorker != null) {
            previewWorker.quit();
            previewWorker = null;
        }
        darkFilm = null;
        darkLook = null;
        darkMenuOpen = false;
        ui.dismiss();
        clearPlaybackFrame();
        playFile = null;
        repaintSoon();
        if (devView != null) {
            root.removeView(devView);
            devView = null;
        }
        setOverlayColour(false);
        if (playView != null) {
            root.removeView(playView);
            try {
                playView.release();
            } catch (Throwable t) {
                log("release image view failed: " + t);
            }
            playView = null;
        }
        ui.playback = false;
        surfaceView.setVisibility(View.VISIBLE);
        if (reopen && openCamera()) startShooting();
    }

    /** Detach both layers before recycling their buffers or assigning a new photo. */
    private void clearPlaybackFrame() {
        if (playView != null) {
            playView.setVisibility(View.INVISIBLE);
            try {
                playView.setOptimizedImage(null);
            } catch (Throwable t) {
                log("clear image failed: " + t);
            }
        }
        if (devView != null) {
            devView.setVisibility(View.GONE);
            devView.setImageBitmap(null);
        }
        releasePlayImage();
        releaseDevImage();
        releaseDevBitmap();
    }

    private void releaseDevImage() {
        if (devImage != null) {
            try {
                devImage.release();
            } catch (Throwable ignored) {
            }
            devImage = null;
        }
    }

    /** Full colour (8 bits per channel) or the camera's usual 4-bit overlay. */
    private void setOverlayColour(boolean full) {
        try {
            Gpelibrary.changeFrameBufferPixel(full ? Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888 : Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444);
        } catch (Throwable t) {
            log("overlay colour change failed: " + t);
        }
    }

    private void releaseDevBitmap() {
        if (devBitmap != null) {
            devBitmap.recycle();
            devBitmap = null;
        }
    }

    private void releasePlayImage() {
        if (playImage != null) {
            try {
                playImage.release();
            } catch (Throwable ignored) {
            }
            playImage = null;
        }
    }

    private void loadIndex() {
        playFiles.clear();
        try {
            playFiles.addAll(SonyPhotoIndex.list(getContentResolver()));
        } catch (Throwable unavailable) {
            log("playback query failed: " + unavailable);
        }
    }

    private boolean cardBusy() {
        return takingPicture || pendingShots != 0 || developer.pending() != 0 || writingVideo;
    }

    private void beginDelete() {
        if (cardBusy()) {
            showMessage("正在保存照片，请稍候");
            return;
        }
        if (displayed == null || !displayed.valid()) {
            showMessage(playDevShown ? "请检查存储卡" : "无法单独删除，请用机身回放核对");
            return;
        }
        confirmation = new PlaybackFiles.Confirmation(displayed);
        ui.message = "";
        ui.deleteName = displayed.file.getName();
        ui.deleteSelected = false;
        finder.invalidate();
    }

    private void dismissDelete() {
        confirmation = null;
        ui.deleteName = "";
        handler.removeCallbacks(slowDelete);
        ui.deleteSlow = ui.deleting = ui.deleteSelected = false;
        finder.invalidate();
    }

    private boolean handleDelete(int scan) {
        if (deleteRunning) return true;
        if (confirmation == null) return false;
        switch (scan) {
            case ScalarInput.ISV_KEY_LEFT:
            case ScalarInput.ISV_KEY_RIGHT:
                ui.deleteSelected = confirmation.selected = scan == ScalarInput.ISV_KEY_RIGHT;
                finder.invalidate();
                break;
            case ScalarInput.ISV_KEY_ENTER:
                if (!confirmation.selected) dismissDelete();
                else if (cardBusy() || !confirmation.accepts(displayed)) {
                    dismissDelete();
                    showMessage("文件已变更或正在保存，请重新回放");
                } else deleteConfirmed(confirmation.target);
                break;
            case ScalarInput.ISV_KEY_PLAY:
            case ScalarInput.ISV_KEY_DELETE:
            case ScalarInput.ISV_KEY_SK2:
            case ScalarInput.ISV_KEY_FN:
            case ScalarInput.ISV_KEY_S1_1:
            case ScalarInput.ISV_KEY_S2:
                dismissDelete();
                break;
        }
        return true;
    }

    private void deleteConfirmed(final PlaybackFiles.Target target) {
        final SonyPhotoIndex.Entry entry = playFiles.get(playIndex);
        deleteRunning = ui.deleting = true;
        handler.postDelayed(slowDelete, 12000);
        confirmation = null;
        previewGen++;
        finder.invalidate();
        clearPlaybackFrame();
        // Camera access was already relinquished on entry to playback. Keep blocking I/O off the UI.
        new Thread(new Runnable() {
            public void run() {
                String error = "无法确认结果，请检查存储卡";
                try {
                    if (target.valid()) {
                        if (target.copy) error = target.deleteCopy() ? null : "未删除，请检查存储卡";
                        else error = SonyPhotoIndex.delete(getContentResolver(), entry, target.file);
                    }
                } catch (Throwable failure) { /* no retry and no direct fallback for a camera shot */ }
                final String result = error;
                // The ordinary handler queue is cleared on pause. Always clear the in-flight flag.
                runOnUiThread(new Runnable() {
                    public void run() { afterDelete(target, result); }
                });
            }
        }, "photo-delete").start();
    }

    private void afterDelete(PlaybackFiles.Target target, String error) {
        deleteRunning = false;
        if (pausing) return;
        dismissDelete();
        if (!playback) {
            if (camera == null && openCamera()) startShooting();
        } else if (target.copy) {
            showPhoto();
        } else {
            // Deleting a shot can renumber all Sony entries. Never reuse the old IDs.
            loadIndex();
            if (target.file.equals(knownPhoto) || target.file.equals(knownJpeg)) {
                File dcim = new File(Environment.getExternalStorageDirectory(), "DCIM");
                knownPhoto = newestPhoto(dcim);
                knownJpeg = newestJpeg(dcim);
            }
            if (playFiles.isEmpty()) closePlayback(true);
            else {
                playIndex = Math.min(playIndex, playFiles.size() - 1);
                showPhoto();
            }
        }
        showMessage(error == null ? "已删除  " + target.file.getName() : error);
    }

    private boolean onPlaybackKey(int scan) {
        if (handleDelete(scan)) return true;
        if (darkMenuOpen) {
            switch (scan) {
                case ScalarInput.ISV_KEY_UP:
                    darkRow = (darkRow + DARK_ROWS.length - 1) % DARK_ROWS.length;
                    refreshDarkMenu();
                    return true;
                case ScalarInput.ISV_KEY_DOWN:
                    darkRow = (darkRow + 1) % DARK_ROWS.length;
                    refreshDarkMenu();
                    return true;
                case ScalarInput.ISV_KEY_RIGHT:
                case ScalarInput.ISV_DIAL_KURU_CLOCKWISE:
                case ScalarInput.ISV_DIAL_3_CLOCKWISE:
                case ScalarInput.ISV_DIAL_1_CLOCKWISE:
                case ScalarInput.ISV_DIAL_2_CLOCKWISE:
                    darkMenuChange(1);
                    return true;
                case ScalarInput.ISV_KEY_LEFT:
                case ScalarInput.ISV_DIAL_KURU_COUNTERCW:
                case ScalarInput.ISV_DIAL_3_COUNTERCW:
                case ScalarInput.ISV_DIAL_1_COUNTERCW:
                case ScalarInput.ISV_DIAL_2_COUNTERCW:
                    darkMenuChange(-1);
                    return true;
                case ScalarInput.ISV_KEY_FN:
                    closeDarkMenu();
                    return true;
            }
        }
        switch (scan) {
            case ScalarInput.ISV_KEY_RIGHT:
            case ScalarInput.ISV_DIAL_KURU_CLOCKWISE:
            case ScalarInput.ISV_DIAL_3_CLOCKWISE:
                stepPhoto(1);
                return true;
            case ScalarInput.ISV_KEY_LEFT:
            case ScalarInput.ISV_DIAL_KURU_COUNTERCW:
            case ScalarInput.ISV_DIAL_3_COUNTERCW:
                stepPhoto(-1);
                return true;
            // darkroom: up/down or the front/rear dials try films on the photo on screen
            case ScalarInput.ISV_KEY_DOWN:
            case ScalarInput.ISV_DIAL_1_CLOCKWISE:
            case ScalarInput.ISV_DIAL_2_CLOCKWISE:
                stepDarkFilm(1);
                return true;
            case ScalarInput.ISV_KEY_UP:
            case ScalarInput.ISV_DIAL_1_COUNTERCW:
            case ScalarInput.ISV_DIAL_2_COUNTERCW:
                stepDarkFilm(-1);
                return true;
            case ScalarInput.ISV_KEY_FN:
                openDarkMenu();
                return true;
            case ScalarInput.ISV_KEY_CUSTOM2:
                if (darkFilm != null) {
                    int i = 0;
                    while (i < STRENGTHS.length && STRENGTHS[i] != darkStrength) i++;
                    darkStrength = STRENGTHS[(i + 1) % STRENGTHS.length];
                    showDeveloped = true;
                    requestPreview();
                    refreshPlayInfo();
                    refreshDarkMenu();
                }
                return true;
            case ScalarInput.ISV_KEY_ENTER:
                saveDarkroomCopy();
                return true;
            case ScalarInput.ISV_KEY_DELETE:
            case ScalarInput.ISV_KEY_SK2:
                if (darkFilm != null || darkMenuOpen) {
                    darkFilm = null;
                    darkLook = null;
                    closeDarkMenu();
                    showDeveloped = true;
                    showPhoto();
                    showMessage("已退出试色");
                } else beginDelete();
                return true;
            case ScalarInput.ISV_KEY_PLAY:
            case ScalarInput.ISV_KEY_S1_1:
            case ScalarInput.ISV_KEY_S2:
                closePlayback(true);
                return true;
            case ScalarInput.ISV_KEY_CUSTOM1:
                showDeveloped = !showDeveloped;
                showPhoto();
                refreshDarkMenu();
                return true;
        }
        return true;
    }

    /** dir 1 = older photo, -1 = newer. */
    private void stepPhoto(int dir) {
        int i = playIndex + dir;
        if (i < 0 || i >= playFiles.size()) return;
        playIndex = i;
        showPhoto();
    }

    private void showPhoto() {
        previewGen++;
        displayed = null;
        displayedLabel = null;
        clearPlaybackFrame();
        String data = playFiles.get(playIndex).data;
        String folder = null;
        boolean originalShown = false;
        OptimizedImage img = null;
        String info = "";
        int orientation = 1;
        String name = null;
        try {
            OptimizedImageFactory.Options o = new OptimizedImageFactory.Options();
            o.imageType = 3;
            // without a colour type the picture is shown untagged, which looks lighter than Sony's own playback
            o.colorType = OptimizedImageFactory.Options.SRGB;
            o.bBasicInfo = true;
            o.bCamInfo = true;
            img = OptimizedImageFactory.decodeImage(data, o);
            AvindexContentInfo ci = o.outContentInfo;
            if (ci != null) {
                double t = ci.getAttributeDouble(AvindexContentInfo.TAG_EXPOSURE_TIME, 0);
                int iso = ci.getAttributeInt(AvindexContentInfo.TAG_ISO, 0);
                if (t > 0) info += (t < 1 ? "1/" + Math.round(1 / t) : String.format("%.1f\"", t)) + "   ";
                if (iso > 0) info += "ISO " + iso + "   ";
                orientation = ci.getAttributeInt(AvindexContentInfo.TAG_ORIENTATION, 1);
                // playback hands out avindex:// ids; the file name comes from the photo's info
                name = ci.getAttribute(AvindexContentInfo.TAG_DCF_TBL_FILE_NAME);
                folder = ci.getAttribute(AvindexContentInfo.TAG_DCF_TBL_DIR_NAME);
            }
        } catch (Throwable t) {
            log("decode original failed: " + t);
        }
        playImage = img;
        if (name == null || name.length() == 0 || folder == null) {
            try {
                AvindexContentInfo full = AvindexStore.Images.Media.getImageInfo(data);
                if (full != null) {
                    if (name == null || name.length() == 0) name = full.getAttribute(AvindexContentInfo.TAG_DCF_TBL_FILE_NAME);
                    folder = full.getAttribute(AvindexContentInfo.TAG_DCF_TBL_DIR_NAME);
                }
            } catch (Throwable t) {
                log("file name lookup failed: " + t);
            }
        }
        if (name == null || name.length() == 0) name = new File(data).getName();
        File card = Environment.getExternalStorageDirectory();
        File original = PlaybackFiles.find(card, folder, name);
        playFile = PlaybackFiles.jpegIfPaired(original);
        File dev = copies.newestCopy(playFile);
        boolean hasDev = dev != null;
        playName = name;
        playOrientation = orientation;
        playExif = info;
        // while a film is being tried the original shows first, then the preview replaces it
        boolean previewing = darkFilm != null && showDeveloped;
        boolean devShown = false;
        try {
            playView.setDisplayType(OptimizedImageView.DisplayType.DISPLAY_TYPE_CENTER_INNER);
        } catch (Throwable t) {
            log("set playback display type failed: " + t);
        }
        if (hasDev && showDeveloped && !previewing) {
            // Sony's viewer shows full colour; try it first
            try {
                OptimizedImageFactory.Options o = new OptimizedImageFactory.Options();
                o.imageType = 3;
                o.colorType = OptimizedImageFactory.Options.SRGB;
                devImage = OptimizedImageFactory.decodeImage(dev.getAbsolutePath(), o);
            } catch (Throwable t) {
                log("viewer decode of copy failed: " + t);
                devImage = null;
            }
            if (devImage != null) {
                try {
                    playView.setOptimizedImage(devImage);
                    playView.setVisibility(View.VISIBLE);
                    devShown = true;
                } catch (Throwable t) {
                    log("viewer show of copy failed: " + t);
                    // A failed surface update can still leave the viewer holding this image.
                    // Keep it alive until the next clear, when the view is detached.
                    playView.setVisibility(View.INVISIBLE);
                }
            }
            if (!devShown) devShown = showDevCopy(dev, orientation);
        }
        if (!devShown && img != null) {
            try {
                playView.setOptimizedImage(img);
                playView.setVisibility(View.VISIBLE);
                originalShown = true;
            } catch (Throwable t) {
                log("show original failed: " + t);
            }
        }
        // Sony's viewer seems to render a RAW afresh, without the film look; the saved preview inside the ARW has it
        plainPreview = showDeveloped && !devShown && darkFilm == null && playFile != null
                && playFile.getName().toUpperCase(Locale.US).endsWith(".ARW");
        if (plainPreview) {
            if (previewWorker == null) {
                previewWorker = new PreviewWorker();
                previewWorker.start();
            }
            int[] ramp = new int[1024];
            for (int i = 0; i < 1024; i++) ramp[i] = i;
            previewWorker.request(playFile, playOrientation, new FilmLook(ramp, IDENTITY, 100), ++previewGen);
        }
        if (devShown) {
            displayed = new PlaybackFiles.Target(card, playFile, dev);
            displayedLabel = copies.label(playFile, dev);
        } else if (originalShown && original != null) {
            // A failed copy decode must never turn a request to delete the copy into an original deletion.
            if (!hasDev || !showDeveloped) displayed = new PlaybackFiles.Target(card, original, original);
            displayedLabel = shotFilms.get(PlaybackFiles.stamp(original));
            if (displayedLabel == null) displayedLabel = shotFilms.get(name.toUpperCase(Locale.US));
        }
        playHasDev = hasDev;
        playDevShown = devShown;
        refreshPlayInfo();
        if (!originalShown && !devShown && !plainPreview && !previewing) showMessage("无法显示这张照片");
        if (previewing) requestPreview();
    }

    private void refreshPlayInfo() {
        if (!playback) return;
        ui.playback = true;
        ui.recording = false;
        ui.status = developing > 0 ? "保存中 " + developing : "";
        boolean preview = darkFilm != null && showDeveloped;
        ui.brand = preview ? "预览    " + FilmNames.brand(darkFilm.brand)
                : "";
        ui.title = preview ? displayFilm(darkFilm) : displayedLabel == null || "无胶片记录".equals(displayedLabel) ? "" : displayedLabel;
        ui.strength = preview ? darkStrength + "%" : "";
        ui.playCount = (playIndex + 1) + "/" + playFiles.size();
        ui.playLine = (playDevShown && !preview && displayed != null ? displayed.file.getName() : playName) + "    " + playExif;
        if (darkFilm != null) {
            ui.playKeys = body.compact ? "上下换胶片    DISP 对比    Fn 调强度    中心键另存"
                    : "上下换胶片    C1 对比    C2 强度    中心键另存    Fn 菜单";
        } else {
            String compare = body.compact ? "DISP 对比    " : "C1 对比    ";
            ui.playKeys = "左右翻页    上下试色    " + (playHasDev ? compare : "") + (body.compact ? "删除键删除" : "C4 删除");
        }
        finder.invalidate();
    }

    // ---------------- darkroom ----------------

    private void stepDarkFilm(int dir) {
        // Keep the current shooting look for the first preview. Later steps match the live wheel.
        FilmLibrary.Film next = darkFilm == null && film != null ? film : library.step(darkFilm, darkFilm == null ? 1 : dir);
        if (next == null) return;
        darkFromFavourites = false;
        setDarkFilm(next);
    }

    private void openDarkMenu() {
        List<String> brands = menuBrands();
        FilmLibrary.Film cur = darkFilm != null ? darkFilm : film;
        darkBrand = 0;
        darkBrandFilm = 0;
        if (cur != null) {
            boolean keepFavourite = darkFilm != null && darkFromFavourites && isFavourite(cur);
            darkBrand = Math.max(0, brands.indexOf(keepFavourite ? FAVOURITES : cur.brand));
            darkBrandFilm = Math.max(0, menuFilms(brands.get(darkBrand)).indexOf(cur));
        }
        darkMenuOpen = true;
        darkRow = 1;
        applyDarkMenuFilm();
    }

    private void closeDarkMenu() {
        if (!darkMenuOpen) return;
        darkMenuOpen = false;
        ui.dismiss();
        refreshPlayInfo();
        repaintSoon();
    }

    private void darkMenuChange(int dir) {
        List<String> brands = menuBrands();
        switch (darkRow) {
            case 0:
                darkBrand = (Math.min(darkBrand, brands.size() - 1) + dir + brands.size()) % brands.size();
                darkBrandFilm = 0;
                applyDarkMenuFilm();
                break;
            case 1: {
                int n = menuFilms(brands.get(Math.min(darkBrand, brands.size() - 1))).size();
                if (n > 0) {
                    darkBrandFilm = (Math.min(darkBrandFilm, n - 1) + dir + n) % n;
                    applyDarkMenuFilm();
                }
                break;
            }
            default:
                darkStrength = Math.max(5, Math.min(100, darkStrength + dir * 5));
                showDeveloped = true;
                requestPreview();
                refreshPlayInfo();
                refreshDarkMenu();
        }
    }

    /** Previews the film highlighted in the darkroom menu. */
    private void applyDarkMenuFilm() {
        List<String> brands = menuBrands();
        darkBrand = Math.min(darkBrand, brands.size() - 1);
        String group = brands.get(darkBrand);
        List<FilmLibrary.Film> rows = menuFilms(group);
        if (rows.isEmpty()) return;
        darkBrandFilm = Math.min(darkBrandFilm, rows.size() - 1);
        darkFromFavourites = FAVOURITES.equals(group);
        setDarkFilm(rows.get(darkBrandFilm));
    }

    private void refreshDarkMenu() {
        if (!playback || !darkMenuOpen) return;
        List<String> brands = menuBrands();
        darkBrand = Math.min(darkBrand, brands.size() - 1);
        String brand = brands.get(darkBrand);
        List<FilmLibrary.Film> list = menuFilms(brand);
        int index = Math.min(darkBrandFilm, list.size() - 1);
        FilmLibrary.Film item = index < 0 ? null : list.get(index);
        String[] values = {FilmNames.brand(brand), displayFilm(item), darkStrength + "%"};
        String[] notes = {(darkBrand + 1) + "/" + brands.size(), (index + 1) + "/" + list.size(),
                showDeveloped ? fitLabel(item) : "对比中"};
        ui.menu(DARK_ROWS, values, notes, darkRow, darkStrength,
                "上下选项    左右调整    中心键另存    Fn 收起", credit(item));
        finder.invalidate();
    }

    private void setDarkFilm(FilmLibrary.Film f) {
        try {
            darkLook = FilmLibrary.load(getAssets(), f);
            darkFilm = f;
        } catch (Throwable t) {
            log("darkroom film load failed: " + t);
            showMessage("无法载入  " + displayFilm(f));
            return;
        }
        showDeveloped = true;
        requestPreview();
        refreshPlayInfo();
        refreshDarkMenu();
    }

    private FilmLook darkFilmLook() {
        return darkFilm == null || darkLook == null ? null : new FilmLook(darkLook.gamma, darkLook.matrix, darkStrength);
    }

    /** Asks the background worker for the photo on screen with the darkroom film on it. */
    private void requestPreview() {
        FilmLook fl = darkFilmLook();
        if (fl == null) return;
        if (playFile == null) {
            showMessage("存储卡中找不到  " + playName);
            return;
        }
        if (previewWorker == null) {
            previewWorker = new PreviewWorker();
            previewWorker.start();
        }
        previewWorker.request(playFile, playOrientation, fl, ++previewGen);
    }

    private void showPreview(Bitmap b, int gen) {
        if (!playback || gen != previewGen || devView == null || (darkFilm == null && !plainPreview) || !showDeveloped) {
            b.recycle();
            return;
        }
        Bitmap old = devBitmap;
        devBitmap = b;
        devView.setImageBitmap(b);
        devView.setVisibility(View.VISIBLE);
        // Sony's viewer draws on its own layer above the app's views, so hide it under the preview
        if (playView != null) playView.setVisibility(View.INVISIBLE);
        if (old != null && old != b) old.recycle();
    }

    /** Centre button in playback: saves a copy of the photo with the previewed film (and any develop effects). */
    private void saveDarkroomCopy() {
        if (playFile == null) {
            showMessage("存储卡中找不到  " + playName);
            return;
        }
        if (darkFilm == null && !developOn()) {
            showMessage("请先按上下键选择胶片");
            return;
        }
        if (developer.pending() >= 6) {
            showMessage("还有 " + developer.pending() + " 张正在保存，请稍候");
            return;
        }
        boolean raw = playFile.getName().toUpperCase().endsWith(".ARW");
        Develop.Options opt = new Develop.Options();
        opt.look = darkFilmLook();
        opt.halation = halation;
        opt.grain = grainFor(darkFilm != null ? darkFilm : film);
        opt.lightLeak = lightLeak;
        // a RAW is developed from the 1616 px preview inside it, which is already small
        opt.sample = raw ? 1 : largeCopy ? 2 : 4;
        opt.monochrome = darkFilm != null && "Black & white".equals(darkFilm.type);
        opt.seed = playFile.getName().hashCode() * 31L + System.currentTimeMillis();
        String label = darkFilm == null ? displayedLabel : FilmNames.brand(darkFilm.brand) + " "
                + displayFilm(darkFilm) + " " + darkStrength + "%";
        if (darkFilm == null && playDevShown) {
            label = shotFilms.get(PlaybackFiles.stamp(playFile));
            if (label == null) label = shotFilms.get(playName.toUpperCase(Locale.US));
        }
        String out = developer.addCopy(playFile, opt, label == null ? "无胶片记录" : label);
        if (out == null) {
            showMessage("已达保存上限");
            return;
        }
        log("darkroom copy " + playFile.getName() + " -> " + out + " film " + (darkFilm == null ? "none" : darkFilm.name) + " " + darkStrength + "%");
        showMessage("正在保存  " + out + ".JPG" + (raw ? "    RAW 预览" : ""));
    }

    /**
     * Makes film previews off the main thread: decodes the photo once at about screen size, then puts each
     * requested film on a copy of those pixels. Only the newest request matters; older ones are skipped.
     */
    private class PreviewWorker extends Thread {
        private File wantFile;
        private int wantOrientation, wantGen;
        private FilmLook wantLook;
        private boolean pending, quit;
        // the photo on screen, decoded once
        private File baseFile;
        private long baseSize, baseModified;
        private int baseOrientation;
        private int[] base, out;
        private int bw, bh;

        PreviewWorker() {
            super("film-preview");
        }

        synchronized void request(File f, int orientation, FilmLook look, int gen) {
            wantFile = f;
            wantOrientation = orientation;
            wantLook = look;
            wantGen = gen;
            pending = true;
            notifyAll();
        }

        synchronized void quit() {
            quit = true;
            notifyAll();
        }

        private synchronized boolean superseded() {
            return pending || quit;
        }

        @Override
        public void run() {
            while (true) {
                File f;
                int orientation;
                final int gen;
                FilmLook look;
                synchronized (this) {
                    while (!pending && !quit) {
                        try {
                            wait();
                        } catch (InterruptedException e) {
                            return;
                        }
                    }
                    if (quit) return;
                    pending = false;
                    f = wantFile;
                    orientation = wantOrientation;
                    look = wantLook;
                    gen = wantGen;
                }
                try {
                    final long t0 = System.currentTimeMillis();
                    long sizeOnDisk = f.length(), modified = f.lastModified();
                    final boolean fresh = !f.equals(baseFile) || orientation != baseOrientation
                            || sizeOnDisk != baseSize || modified != baseModified;
                    if (fresh) {
                        baseFile = null;
                        base = null;
                        load(f, orientation);
                        baseFile = f;
                        baseSize = sizeOnDisk;
                        baseModified = modified;
                        baseOrientation = orientation;
                    }
                    if (superseded()) continue;
                    final long t1 = System.currentTimeMillis();
                    int[] pixels = base;
                    if (!look.isIdentity()) {
                        if (out == null || out.length != base.length) out = new int[base.length];
                        System.arraycopy(base, 0, out, 0, base.length);
                        look.apply(out, 0, out.length);
                        pixels = out;
                    }
                    if (superseded()) continue;
                    final Bitmap b = Bitmap.createBitmap(pixels, bw, bh, Bitmap.Config.ARGB_8888);
                    final long t2 = System.currentTimeMillis();
                    final String size = bw + "x" + bh, name = f.getName();
                    runOnUiThread(new Runnable() {
                        public void run() {
                            log("preview " + name + " " + size + (fresh ? " decode " + (t1 - t0) + " ms," : "") + " film " + (t2 - t1) + " ms");
                            showPreview(b, gen);
                        }
                    });
                } catch (final Throwable t) {
                    out = null;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            log("film preview failed: " + t);
                            if (playback && gen == previewGen) {
                                showMessage(t instanceof OutOfMemoryError ? "可用内存不足，暂时无法预览"
                                        : "无法预览这张照片");
                            }
                        }
                    });
                }
            }
        }

        /** Decodes the photo (or the preview inside a RAW) at roughly screen size into base. */
        private void load(File f, int orientation) throws IOException {
            Bitmap b = decodePlaybackBitmap(f, orientation, 640);
            try {
                bw = b.getWidth();
                bh = b.getHeight();
                int[] px = new int[bw * bh];
                b.getPixels(px, 0, bw, 0, 0, bw, bh);
                base = px;
            } finally {
                b.recycle();
            }
        }
    }

    private static Bitmap decodePlaybackBitmap(File file, int orientation, int size) throws IOException {
        byte[] jpeg = null;
        if (file.getName().toUpperCase(Locale.US).endsWith(".ARW")) {
            jpeg = ArwPreview.read(file);
            if (jpeg == null) throw new IOException("no preview inside the RAW file");
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        if (jpeg == null) BitmapFactory.decodeFile(file.getPath(), options);
        else BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("invalid image dimensions");
        options.inJustDecodeBounds = false;
        options.inSampleSize = PlaybackFiles.previewSampleSize(options.outWidth, options.outHeight, size);
        Bitmap decoded = jpeg == null ? BitmapFactory.decodeFile(file.getPath(), options)
                : BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        if (decoded == null) throw new IOException("cannot decode " + file.getName());
        int degrees = orientation == 6 ? 90 : orientation == 3 ? 180 : orientation == 8 ? 270 : 0;
        if (degrees == 0) return decoded;
        Bitmap rotated = null;
        try {
            Matrix matrix = new Matrix();
            matrix.postRotate(degrees);
            rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), matrix, true);
            return rotated;
        } finally {
            if (rotated != decoded) decoded.recycle();
        }
    }

    /** Decodes the developed copy at screen size and shows it over the original. */
    private boolean showDevCopy(File dev, int orientation) {
        try {
            devBitmap = decodePlaybackBitmap(dev, orientation, 800);
            devView.setImageBitmap(devBitmap);
            devView.setVisibility(View.VISIBLE);
            return true;
        } catch (Throwable t) {
            log("showDevCopy failed: " + t);
            devView.setVisibility(View.GONE);
            devView.setImageBitmap(null);
            releaseDevBitmap();
            return false;
        }
    }

    /** Photo file name -> film it was shot with, from FILMSIMC/SHOTS.TXT. */
    private static Map<String, String> readShotLog() {
        Map<String, String> map = new HashMap<String, String>();
        File f = new File(new File(Environment.getExternalStorageDirectory(), "FILMSIMC"), "SHOTS.TXT");
        if (!f.isFile()) return map;
        try {
            BufferedReader br = new BufferedReader(new FileReader(f));
            try {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split("\t");
                    if (parts.length >= 2 && !"?".equals(parts[0])) {
                        String legacy = parts[0].toUpperCase(Locale.US);
                        if (parts.length >= 4) {
                            map.put(parts[3], parts[1]);
                            map.remove(legacy);
                        } else map.put(legacy, parts[1]);
                    }
                }
            } finally {
                br.close();
            }
        } catch (IOException ignored) {
        }
        return map;
    }

    // ---------------- preview ----------------

    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (camera != null) startPreview();
    }

    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
    }

    private void startPreview() {
        try {
            camera.getNormalCamera().setPreviewDisplay(surfaceHolder);
            camera.getNormalCamera().startPreview();
        } catch (Throwable t) {
            log("preview failed: " + t);
        }
    }

    // ---------------- keys ----------------

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int scan = event.getScanCode();
        log("down " + scan + " code " + keyCode + " rep " + event.getRepeatCount() + " t " + event.getEventTime() + " menu " + menuOpen);
        if (deleteRunning || (confirmation != null && event.getRepeatCount() > 0)) return true;
        if (isToggleKey(scan)) {
            // holding a button a moment too long repeats it, which closed and reopened the menu
            long now = event.getEventTime();
            if (event.getRepeatCount() > 0 || (scan == lastToggleKey && now - lastToggleTime < TOGGLE_GAP_MS)) return true;
            lastToggleKey = scan;
            lastToggleTime = now;
        }
        if (playback) return onPlaybackKey(body.compact && scan == ScalarInput.ISV_KEY_DISP
                ? ScalarInput.ISV_KEY_CUSTOM1 : scan);
        if (camera == null) {
            if (scan == ScalarInput.ISV_KEY_MENU || scan == ScalarInput.ISV_KEY_SK1) return true;
            return super.onKeyDown(keyCode, event);
        }
        if (scan == ScalarInput.ISV_KEY_MODE_DIAL || (scan >= 534 && scan <= 551)) {
            applyModeDial();
            return true;
        }
        switch (scan) {
            case ScalarInput.ISV_KEY_S1_1:
                closeMenu();
                stopMagnifier();
                if (halfPressed) return true;
                halfPressed = true;
                if (!movieMode && focus.manual(camera)) return true;
                try {
                    camera.getNormalCamera().autoFocus(null);
                    autofocusStarted = true;
                } catch (Throwable t) {
                    log("autoFocus failed: " + t);
                }
                return true;
            case ScalarInput.ISV_KEY_S1_2:
                return true;
            case ScalarInput.ISV_KEY_S2:
                closeMenu();
                if (recording) return true;
                if (movieMode) {
                    switchMode(false);
                    showMessage("拍照模式");
                    return true;
                }
                shoot();
                return true;
            case ScalarInput.ISV_KEY_STASTOP:
            case ScalarInput.ISV_KEY_2ND_STASTOP:
                toggleRecording();
                return true;
            case ScalarInput.ISV_DIAL_2_CLOCKWISE:
            case ScalarInput.ISV_DIAL_2_COUNTERCW:
                turnDial(rearDial, scan == ScalarInput.ISV_DIAL_2_CLOCKWISE ? 1 : -1, true);
                return true;
            case ScalarInput.ISV_DIAL_1_CLOCKWISE:
            case ScalarInput.ISV_DIAL_1_COUNTERCW:
                turnDial(frontDial, scan == ScalarInput.ISV_DIAL_1_CLOCKWISE ? 1 : -1, false);
                return true;
            case ScalarInput.ISV_DIAL_KURU_CLOCKWISE:
            case ScalarInput.ISV_DIAL_KURU_COUNTERCW:
            case ScalarInput.ISV_DIAL_3_CLOCKWISE:
            case ScalarInput.ISV_DIAL_3_COUNTERCW: {
                int dir = (scan == ScalarInput.ISV_DIAL_KURU_CLOCKWISE || scan == ScalarInput.ISV_DIAL_3_CLOCKWISE) ? 1 : -1;
                if (menuOpen) menuChange(dir);
                else stepFilm(dir);
                return true;
            }
            case EV_DIAL:
                applyEvDial();
                return true;
            case ScalarInput.ISV_KEY_UP:
            case ScalarInput.ISV_KEY_DOWN: {
                int dir = scan == ScalarInput.ISV_KEY_DOWN ? 1 : -1;
                if (menuOpen) menuMove(dir);
                else if (magIndex >= 0) moveMagnifier(0, dir * MAG_STEP);
                else if (scan == ScalarInput.ISV_KEY_UP) toggleOverlay();
                else if (body.compact && event.getRepeatCount() == 0) openMenu(menuRow);
                return true;
            }
            case ScalarInput.ISV_KEY_LEFT:
            case ScalarInput.ISV_KEY_RIGHT: {
                int dir = scan == ScalarInput.ISV_KEY_RIGHT ? 1 : -1;
                if (menuOpen) menuChange(dir);
                else if (magIndex >= 0) moveMagnifier(dir * MAG_STEP, 0);
                else if (body.compact && event.getRepeatCount() == 0) {
                    if (dir < 0) compareLook();
                    else cycleStrength();
                }
                return true;
            }
            case ScalarInput.ISV_KEY_WB:
            case ScalarInput.ISV_KEY_CUSTOM3:
            case ScalarInput.ISV_KEY_CUSTOM:
                if (menuOpen) closeMenu();
                else openMenu(ROW_WB);
                return true;
            case ScalarInput.ISV_KEY_ENTER:
                if (body.compact && menuOpen && menuRow == ROW_FILM) {
                    applyPendingSelection();
                    toggleFavourite();
                } else if (menuOpen) closeMenu();
                else cycleMagnifier();
                return true;
            case ScalarInput.ISV_KEY_FN:
                if (menuOpen) closeMenu();
                else openMenu(menuRow);
                return true;
            case ScalarInput.ISV_KEY_CUSTOM1:
                compareLook();
                return true;
            case ScalarInput.ISV_KEY_CUSTOM2:
                if (menuOpen) { applyPendingSelection(); toggleFavourite(); }
                else cycleStrength();
                return true;
            case ScalarInput.ISV_KEY_DISP:
                toggleOverlay();
                return true;
            case ScalarInput.ISV_KEY_DELETE:
            case ScalarInput.ISV_KEY_SK2:
                if (menuOpen && menuRow == ROW_FILM) {
                    pendingSelection = false;
                    handler.removeCallbacks(menuApply);
                    menuFilm = -1;
                    selectFilm(null);
                    refreshMenu();
                    showMessage("已关闭胶片模拟");
                }
                return true;
            case ScalarInput.ISV_KEY_PLAY:
                if (recording || writingVideo) showMessage(recording ? "请先停止录像" : "正在保存视频，请稍候");
                else openPlayback();
                return true;
            case ScalarInput.ISV_KEY_MENU:
            case ScalarInput.ISV_KEY_SK1:
                return true;
        }
        log("unmapped button " + scan);
        return true;
    }

    private void compareLook() {
        applyPendingSelection();
        if (!liveAvailable) {
            showMessage(resetFailed ? "调色未能复位，请按 MENU 退出" : "实时调色不可用，可在回放中试色");
            return;
        }
        if (film == null) return;
        bypass = !bypass;
        applyLook();
        refreshFilmBar();
        refreshMenu();
        if (liveAvailable) showMessage(bypass ? body.compact ? "显示原色，按左键恢复" : "显示原色，按 C1 恢复"
                : displayFilm(film));
    }

    private static boolean isToggleKey(int scan) {
        switch (scan) {
            case ScalarInput.ISV_KEY_FN:
            case ScalarInput.ISV_KEY_ENTER:
            case ScalarInput.ISV_KEY_WB:
            case ScalarInput.ISV_KEY_CUSTOM3:
            case ScalarInput.ISV_KEY_CUSTOM:
            case ScalarInput.ISV_KEY_CUSTOM1:
            case ScalarInput.ISV_KEY_CUSTOM2:
            case ScalarInput.ISV_KEY_DISP:
            case ScalarInput.ISV_KEY_PLAY:
            case ScalarInput.ISV_KEY_DELETE:
            case ScalarInput.ISV_KEY_SK2:
            case ScalarInput.ISV_KEY_STASTOP:
            case ScalarInput.ISV_KEY_2ND_STASTOP:
                return true;
        }
        return false;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        int scan = event.getScanCode();
        log("up " + scan + " code " + keyCode + " t " + event.getEventTime() + " menu " + menuOpen);
        switch (scan) {
            case ScalarInput.ISV_KEY_S1_1:
                halfPressed = false;
                if (camera != null && autofocusStarted) {
                    autofocusStarted = false;
                    try {
                        camera.getNormalCamera().cancelAutoFocus();
                    } catch (Throwable t) {
                        log("cancelAutoFocus failed: " + t);
                    }
                }
                return true;
            case ScalarInput.ISV_KEY_MENU:
            case ScalarInput.ISV_KEY_SK1:
                if (deleteRunning) {
                    if (ui.deleteSlow) finish();
                    return true;
                }
                if (playback && confirmation != null) dismissDelete();
                else if (playback) closePlayback(true);
                else if (menuOpen) closeMenu();
                else exitApp();
                return true;
        }
        return true;
    }

    private void exitApp() {
        if (recording || writingVideo) {
            showMessage(recording ? "请按 MOVIE 停止录像" : "正在保存视频，请稍候");
            return;
        }
        if (takingPicture) {
            showMessage("正在保存照片，请稍候");
            return;
        }
        if (developer != null && developer.pending() > 0 && System.currentTimeMillis() > exitConfirmUntil) {
            exitConfirmUntil = System.currentTimeMillis() + 3000;
            showMessage("正在保存，再按 MENU 放弃并退出");
            return;
        }
        if (developer != null) developer.cancel();
        try {
            new DAConnectionManager(this).finish();
        } catch (Throwable t) {
            log("DAConnectionManager.finish failed: " + t);
        }
        finish();
    }

    private void notifyAppInfo() {
        Intent intent = new Intent("com.android.server.DAConnectionManagerService.AppInfoReceive");
        intent.putExtra("package_name", getComponentName().getPackageName());
        intent.putExtra("class_name", getComponentName().getClassName());
        sendBroadcast(intent);
    }

    // ---------------- display ----------------

    private void toggleOverlay() {
        overlay = !overlay;
        refreshAll();
        repaintSoon();
    }

    private void refreshAll() {
        refreshFilmBar();
        refreshExposureBar();
        refreshMenu();
    }

    private void refreshFilmBar() {
        if (playback) return;
        ui.visible = overlay;
        ui.recording = recording;
        if (recording) {
            int sec = recTime > 100000 ? recTime / 1000 : Math.max(0, recTime);
            ui.status = "录像 " + (sec / 60) + ":" + String.format(Locale.US, "%02d", sec % 60);
        } else if (writingVideo) ui.status = "保存视频";
        else if (movieMode) ui.status = "视频待机";
        else ui.status = developing > 0 ? "保存中 " + developing : "";
        ui.brand = film == null ? "" : FilmNames.brand(film.brand);
        ui.title = film == null ? "原色" : displayFilm(film);
        if (resetFailed) ui.strength = "复位失败  MENU 退出";
        else if (!liveAvailable) ui.strength = "仅回放试色";
        else if (film == null) ui.strength = body.compact ? "下键选胶片" : "Fn 选胶片";
        else if (bypass) ui.strength = body.compact ? "原色  左键恢复" : "原色  C1 恢复";
        else ui.strength = strength + "%";
        finder.invalidate();
    }

    private void refreshExposureBar() {
        if (playback) return;
        ui.visible = overlay;
        List<String> cells = new ArrayList<String>(8);
        cells.add(modeLetter());
        cells.add(formatShutter());
        if (aperture > 0) cells.add(formatAperture());
        cells.add(iso == 0 ? autoIso > 0 ? "ISO 自动 " + autoIso : "ISO 自动" : "ISO " + iso);
        cells.add("auto".equals(wbMode) ? "AWB" : wbLabel(wbMode, kelvin));
        float ev = evIndex * evStep;
        cells.add((ev >= 0 ? "+" : "") + String.format(Locale.US, "%.1f", ev) + " EV");
        if ("manual-exposure".equals(sceneMode) && meterLevel != Integer.MIN_VALUE)
            cells.add("测光 " + meterLevel);
        if (magIndex >= 0 && magIndex < magLevels.size())
            cells.add("放大 " + String.format(Locale.US, "%.1f", magLevels.get(magIndex) / 100f) + "x");
        ui.exposure = cells.toArray(new String[cells.size()]);
        finder.invalidate();
    }

    private String modeLetter() {
        if ("manual-exposure".equals(sceneMode)) return "M";
        if ("shutter-speed".equals(sceneMode)) return "S";
        if ("aperture-priority".equals(sceneMode)) return "A";
        if ("program-auto".equals(sceneMode)) return "P";
        if ("auto".equals(sceneMode)) return "AUTO";
        return "拍照";
    }

    private String formatAperture() {
        float f = aperture / 100f;
        return "F" + (f >= 10 || f == Math.floor(f) && f >= 4 ? String.valueOf(Math.round(f)) : String.format("%.1f", f));
    }

    private String formatShutter() {
        if (shutterD <= 0) return "--";
        if (shutterN == 1 && shutterD > 1) return "1/" + shutterD;
        float s = shutterN / (float) shutterD;
        return (s == Math.floor(s) ? String.valueOf((int) s) : String.format("%.1f", s)) + "\"";
    }

    private final Runnable hideMessage = new Runnable() {
        public void run() {
            ui.message = "";
            repaintSoon();
        }
    };

    /** Full repaints over the next few frames, so every screen buffer drops whatever was just hidden. */
    private void repaintSoon() {
        root.invalidate();
        for (int delay : new int[] {40, 100, 200, 350}) {
            handler.postDelayed(repaint, delay);
        }
    }

    private final Runnable repaint = new Runnable() {
        public void run() {
            root.invalidate();
        }
    };

    private void showMessage(String text) {
        ui.message = text;
        finder.invalidate();
        handler.removeCallbacks(hideMessage);
        handler.postDelayed(hideMessage, 2000);
    }

    // ---------------- settings ----------------

    private void restorePrefs() {
        SharedPreferences prefs = getSharedPreferences("filmsim", MODE_PRIVATE);
        strength = prefs.getInt("strength", 100);
        overlay = prefs.getBoolean("overlay", true);
        // films are remembered by brand and name: the bundled file numbers change when films are added
        String filmKey = prefs.getString("filmname", "");
        film = null;
        if (library != null) {
            for (FilmLibrary.Film f : library.all()) {
                if (filmKey.equals(f.external != null ? f.file : favKey(f))) film = f;
            }
        }
        pendingFilmKey = film == null && filmKey.startsWith("custom:") ? filmKey : null;
        frontDial = Math.max(0, Math.min(TURN_NAMES.length - 1, prefs.getInt("frontdial", 0)));
        rawMode = prefs.getString("rawmode", "");
        rearDial = Math.max(0, Math.min(TURN_NAMES.length - 1, prefs.getInt("reardial", 0)));
        look = null;
        bypass = false;
        savedWb = prefs.getString("wb", null);
        halation = prefs.getBoolean("halation", false);
        grain = Math.max(0, Math.min(GRAIN_NAMES.length - 1, prefs.getInt("grain", 0)));
        lightLeak = prefs.getBoolean("leak", false);
        largeCopy = prefs.getBoolean("largecopy", false);
        dro = Math.max(0, prefs.getInt("dro", 0));
        favourites.clear();
        for (String key : prefs.getString("favourites", "").split("\n")) {
            if (key.length() > 0) favourites.add(key);
        }
        savedKelvin = prefs.getInt("kelvin", 5500);
    }

    private void savePrefs() {
        getSharedPreferences("filmsim", MODE_PRIVATE).edit()
                .putInt("strength", strength)
                .putBoolean("overlay", overlay)
                .putString("filmname", film == null ? "" : film.external != null ? film.file : favKey(film))
                .putInt("frontdial", frontDial)
                .putInt("reardial", rearDial)
                .putString("rawmode", rawMode)
                .putString("wb", savedWb)
                .putInt("kelvin", savedKelvin)
                .putBoolean("halation", halation)
                .putInt("grain", grain)
                .putBoolean("leak", lightLeak)
                .putBoolean("largecopy", largeCopy)
                .putInt("dro", dro)
                .putString("favourites", joinLines(favourites))
                .commit();
    }

    private static String joinLines(Set<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(k);
        }
        return sb.toString();
    }

    // ---------------- log ----------------

    private void openLog() {
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "FILMSIMC");
            dir.mkdirs();
            log = new FileWriter(new File(dir, "LOG.TXT"), true);
        } catch (IOException e) {
            log = null;
        }
    }

    private void closeLog() {
        if (log == null) return;
        try {
            log.close();
        } catch (IOException ignored) {
        }
        log = null;
    }

    /** Writes to FILMSIMC/LOG.TXT, but never while a photo is being saved. */
    private void log(String msg) {
        if (log == null || takingPicture) return;
        try {
            log.write(new SimpleDateFormat("HH:mm:ss").format(new Date()) + " " + msg + "\n");
            log.flush();
        } catch (IOException ignored) {
        }
    }
}
