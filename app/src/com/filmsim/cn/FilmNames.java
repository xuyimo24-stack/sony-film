package com.filmsim.cn;

import java.util.HashMap;

/** Chinese display labels only. Leave film IDs, favourites and the LUT index in their original form. */
final class FilmNames {
    private FilmNames() {}

    static String brand(String value) {
        if (value == null) return "";
        if ("Favourites".equals(value)) return "我的收藏";
        if ("My LUTs".equals(value)) return "我的 LUT";
        if ("Polaroid".equals(value)) return "宝丽来";
        if ("Ilford".equals(value)) return "伊尔福";
        if ("Agfa".equals(value)) return "爱克发";
        if ("Rollei".equals(value)) return "禄来";
        if ("More film".equals(value)) return "其他胶片";
        if ("Kodak".equals(value)) return "柯达";
        if ("Fujifilm".equals(value)) return "富士";
        if ("Hasselblad".equals(value)) return "哈苏风格";
        if ("Leica".equals(value)) return "徕卡风格";
        if ("Ricoh".equals(value)) return "理光 GR";
        if ("Cine".equals(value)) return "电影";
        if ("Spektrafilm".equals(value)) return "光谱模拟";
        if ("Moods".equals(value)) return "氛围";
        if ("Develop".equals(value)) return "显影模拟";
        return value;
    }

    static String type(String value) {
        if (value == null) return "";
        if ("Black & white".equals(value)) return "黑白";
        if ("Colour".equals(value)) return "彩色";
        if ("Cine".equals(value)) return "电影胶片";
        if ("Cinema print".equals(value)) return "电影拷贝";
        if ("Cross-process".equals(value)) return "交叉冲洗";
        if ("Infrared".equals(value)) return "红外";
        if ("Instant".equals(value)) return "即时成像";
        if ("Slide".equals(value)) return "反转片";
        if ("Custom".equals(value)) return "自定义";
        return value;
    }

    // Keep catalogue names and emulsion codes intact. Translate descriptive variants and styles.
    private static final HashMap<String, String> LABELS = new HashMap<String, String>(160);
    static {
        LABELS.put("Natural Colour", "自然色彩");
        LABELS.put("Medium Format Portrait", "中画幅人像");
        LABELS.put("Natural Landscape", "自然风光");
        LABELS.put("Classic", "经典");
        LABELS.put("Vivid", "生动");
        LABELS.put("Contrasty Monochrome", "高反差黑白");
        LABELS.put("M Street", "M 系列人文");

        LABELS.put("GR Positive Film", "正片");
        LABELS.put("GR Negative Film", "负片");
        LABELS.put("GR Hi-Contrast B&W", "高反差黑白");
        LABELS.put("GR Cinema Yellow", "电影黄");
        LABELS.put("GR Cinema Green", "电影绿");
        LABELS.put("GR Bleach Bypass", "漂白旁路");
        LABELS.put("GR Retro", "复古");
        LABELS.put("GR Cross Processing", "交叉冲洗");
        LABELS.put("GR Soft Monotone", "柔调黑白");
        LABELS.put("GR Hard Monotone", "硬调黑白");

        LABELS.put("665 Negative", "665 负片");
        LABELS.put("665 Negative HC", "665 高反差负片");
        LABELS.put("669 Cold", "669 冷调");
        LABELS.put("690 Cold", "690 冷调");
        LABELS.put("690 Warm", "690 暖调");
        LABELS.put("PX-100UV+ Cold", "PX-100UV+ 冷调");
        LABELS.put("PX-100UV+ Warm", "PX-100UV+ 暖调");
        LABELS.put("PX-680 Cold", "PX-680 冷调");
        LABELS.put("PX-680 Warm", "PX-680 暖调");
        LABELS.put("PX-70 Cold", "PX-70 冷调");
        LABELS.put("PX-70 Warm", "PX-70 暖调");
        LABELS.put("Time Zero Expired", "Time Zero 过期");
        LABELS.put("Time Zero Expired Cold", "Time Zero 过期冷调");
        LABELS.put("Elite 100 X-Pro", "Elite 100 正片负冲");
        LABELS.put("Gold 200 Warm", "Gold 200 暖调");
        LABELS.put("HIE Infrared", "HIE 红外");
        LABELS.put("Portra 800 HC", "Portra 800 高反差");
        LABELS.put("FP-100C Cool", "FP-100C 冷调");
        LABELS.put("FP-100C Negative", "FP-100C 负片");
        LABELS.put("FP-100C Slide", "FP-100C 反转片");
        LABELS.put("FP-3000B HC", "FP-3000B 高反差");
        LABELS.put("FP-3000B Negative", "FP-3000B 负片");
        LABELS.put("FP-3000B Negative Early", "FP-3000B 早期负片");
        LABELS.put("Superia 200 X-Pro", "Superia 200 交叉冲洗");
        LABELS.put("Velvia 50 Medium Format", "Velvia 50 中画幅");
        LABELS.put("Provia 100F Medium Format", "Provia 100F 中画幅");
        LABELS.put("Velvia 100F Medium Format", "Velvia 100F 中画幅");
        LABELS.put("Velvia 50 Polarised", "Velvia 50 偏振");
        LABELS.put("Industrial 100", "业务用 100");

        LABELS.put("X-Trans Acros", "ACROS 黑白");
        LABELS.put("X-Trans Acros + G", "ACROS 绿滤镜");
        LABELS.put("X-Trans Acros + R", "ACROS 红滤镜");
        LABELS.put("X-Trans Acros + Ye", "ACROS 黄滤镜");
        LABELS.put("X-Trans Astia", "ASTIA 柔和");
        LABELS.put("X-Trans Classic Chrome", "CC 经典正片");
        LABELS.put("X-Trans Mono", "单色");
        LABELS.put("X-Trans Mono + G", "单色 绿滤镜");
        LABELS.put("X-Trans Mono + R", "单色 红滤镜");
        LABELS.put("X-Trans Mono + Ye", "单色 黄滤镜");
        LABELS.put("X-Trans Pro Neg Hi", "专业负片 高反差");
        LABELS.put("X-Trans Pro Neg Std", "专业负片 标准");
        LABELS.put("X-Trans Provia", "PROVIA 标准");
        LABELS.put("X-Trans Sepia", "棕褐色");
        LABELS.put("X-Trans Velvia", "Velvia 鲜艳");
        LABELS.put("X-Trans Classic Neg", "NC 经典负片");
        LABELS.put("X-Trans Nostalgic Neg", "NN 怀旧负片");
        LABELS.put("X-Trans Eterna", "ETERNA 电影");
        LABELS.put("X-Trans Reala Ace", "REALA ACE");

        LABELS.put("CineStill 800T Cool", "CineStill 800T 冷调");
        LABELS.put("Kodak Tri-X Reversal 7266", "柯达 Tri-X 7266 反转片");
        LABELS.put("Fuji Eterna Bleach Bypass", "富士 ETERNA 银盐保留");
        LABELS.put("Teal & Orange", "青橙色调");
        LABELS.put("Bleach Bypass", "银盐保留");
        LABELS.put("Golden Hour", "黄金时刻");
        LABELS.put("Blue Hour", "蓝调时刻");
        LABELS.put("Day for Night", "日拍夜景");
        LABELS.put("Neon Noir", "暗夜霓虹");
        LABELS.put("Technicolor", "特艺彩色");
        LABELS.put("Technicolor 2-Strip", "双色特艺");
        LABELS.put("70s Faded", "70 年代褪色");
        LABELS.put("Super 8", "超 8 毫米");
        LABELS.put("Matrix Green", "矩阵绿");
        LABELS.put("Pastel Symmetry", "对称粉彩");
        LABELS.put("Desert", "沙漠");
        LABELS.put("Fuji 3510 Print", "富士 3510 拷贝片");
        LABELS.put("Fuji 3513 Print", "富士 3513 拷贝片");
        LABELS.put("Kodak 2383 Print", "柯达 2383 拷贝片");
        LABELS.put("Kodak 2393 Print", "柯达 2393 拷贝片");
        LABELS.put("Kodak 2302 B&W Print", "柯达 2302 黑白拷贝片");
        LABELS.put("CineStill 800T Pushed", "CineStill 800T 迫冲");
        LABELS.put("Kodak Vision3 500T Pushed", "柯达 Vision3 500T 迫冲");
        LABELS.put("Nordic Noir", "北欧冷调");
        LABELS.put("Hong Kong Neon", "港式霓虹");
        LABELS.put("Paris Gold", "巴黎金调");
        LABELS.put("Silver Screen", "黑白银幕");
        LABELS.put("Portra 800 Push 1", "Portra 800 迫冲 1 档");
        LABELS.put("Portra 800 Push 2", "Portra 800 迫冲 2 档");
        LABELS.put("Vision3 50D on 2383", "Vision3 50D 印至 2383");
        LABELS.put("Vision3 250D on 2383", "Vision3 250D 印至 2383");
        LABELS.put("Vision3 200T on 2383", "Vision3 200T 印至 2383");
        LABELS.put("Vision3 500T on 2383", "Vision3 500T 印至 2383");
        LABELS.put("Vision3 250D on 2393", "Vision3 250D 印至 2393");
        LABELS.put("Vision3 500T on 2393", "Vision3 500T 印至 2393");
        LABELS.put("Verita 200D on 2383", "Verita 200D 印至 2383");

        LABELS.put("Pastel Sky", "粉彩天空");
        LABELS.put("Pastel Portrait", "柔彩人像");
        LABELS.put("Airy Blue", "清透蓝");
        LABELS.put("Lilac Dusk", "暮色淡紫");
        LABELS.put("Nordic Night", "北欧之夜");
        LABELS.put("Deep Sky", "深空蓝");
        LABELS.put("Kodak Portra 800 (Push 1)", "柯达 Portra 800 迫冲 1 档");
        LABELS.put("Kodak Portra 800 (Push 2)", "柯达 Portra 800 迫冲 2 档");
        LABELS.put("Kodak Elite Chrome Extra Color 100", "柯达 Elite Chrome 100 增艳");
        LABELS.put("Kodak High Definition 200", "柯达 高清 200");
        LABELS.put("Kodak High Definition 400", "柯达 高清 400");
        LABELS.put("Fujifilm True Definition 400", "富士 真彩 400");
    }

    static String film(String value) {
        if (value == null) return "";
        String label = LABELS.get(value);
        if (label != null) return label;
        if (value.startsWith("Kodak ")) return "柯达 " + value.substring(6);
        if (value.startsWith("Fujifilm ")) return "富士 " + value.substring(9);
        if (value.startsWith("Fuji ")) return "富士 " + value.substring(5);
        if (value.startsWith("Ilford ")) return "伊尔福 " + value.substring(7);
        if (value.startsWith("Eastman ")) return "伊士曼 " + value.substring(8);
        return value;
    }
}
