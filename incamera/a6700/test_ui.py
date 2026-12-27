"""Exercise only the patched menu text functions with local test data. No camera or network."""

import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
FILES = json.loads((HERE / "files.json").read_text())["files"]

# Minimal host-side substitutes for the UI's inputs and the upstream text buffer.
C = r"""
#include <assert.h>
#include <stdio.h>
#include <string.h>
typedef unsigned char u8;
typedef unsigned u32;
typedef unsigned long long u64;
struct pb_buf { char *s; u32 n, cap; };
static void jb_init(struct pb_buf *b,char *s,u32 cap) {
    *b=(struct pb_buf){s,0,cap}; s[0]=0;
}
static void jb_raw(struct pb_buf *b,const char *s,u32 n) {
    assert(b->n+n<b->cap);
    memcpy(b->s+b->n,s,n); b->n+=n; b->s[b->n]=0;
}
static void jb_str(struct pb_buf *b,const char *s) { jb_raw(b,s,strlen(s)); }
static void jb_u64(struct pb_buf *b,u64 x) {
    char s[32]; snprintf(s,sizeof(s),"%llu",x); jb_str(b,s);
}
#define pb_strcopy(dest,src,n) snprintf((dest),(n),"%s",(src))
#define pb_streq(a,b,n) (!strncmp(a,b,n))
#define pb_memeq(a,b,n) (!memcmp(a,b,n))
enum { PB_MENU_ROW_COUNT=4, PB_ROW_MANAGE_ID,PB_ROW_CONN_ID,PB_ROW_VER_ID,PB_ROW_ADV_ID,
       PB_LEAF_MANAGE_STATUS,PB_MENU_LEAF_WIFI,PB_LEAF_CONN_PORT,PB_LEAF_CONN_PIN,
       PB_LEAF_VER_CUR,PB_LEAF_VER_PENDING,PB_LEAF_VER_PREV,PB_MENU_LEAF_DEV,
       PB_MENU_LEAF_UNINSTALL,PB_MENU_LEAF_WIFI_BOOT,PB_MENU_LEAF_SAFE,
       PB_MENU_LEAF_APP_BASE=50, PB_MENU_MAX_APP_LEAVES=12, PB_SD_SAFE_TRIGGERED=2,
       PB_MODE_AUTO,PB_MODE_DISABLED,PB_CORE_PENDING_STAGED,PB_CORE_PENDING_ROLLED_BACK,
       PB_CFG_DEV_MODE=1,PB_CFG_WIFI_ON_BOOT=2,PB_CFG_SAFE_NEXT_BOOT=4,PB_HTTP_PORT=0 };
#define PB_CORE_VERSION_STR "1.1.2"
struct pb_loaded_app {
    int used,ephemeral,quarantined,running,persistent,needs_reboot,config_mode;
    struct { char app_id[64],display_name[64]; } man;
};
static struct pb_loaded_app g_apps[12];
static u32 g_app_count,g_pb_factory_uninstalled,g_boot_in_progress,g_boot_done,g_boot_total;
static u32 g_sd_state,g_core_state_valid,g_core_just_confirmed,g_prev_boot_valid;
static char g_boot_cur_name[64];
static struct { u32 flags; } g_cfg;
static struct { u32 safe_mode,boot_gen,phases_failed; } g_log,g_prev_boot_log;
static struct { u32 active,port; char wlan_ip[32],pin[8]; } g_wifi;
static struct { u32 pending_status,pending_ver,failed_ver; } g_core_state;
#define pb_persistent(a) ((a)->persistent)
static void pb_refresh_wlan_ip(void) {}
static const char *pb_menu_uninstall_label(void) { return ""; }
enum { PB_CLOOK_CUSTOM_SLOTS=10, PB_CLOOK_CUSTOM_FIRST=100, PB_CLOOK_EXT_LAST=109,
       PB_CLOOK_TITLE_RES_BASE=200, PB_CLOOK_VALUE_RES_BASE=300, PB_CLOOK_MENU_ROW_ID=400,
       PB_CLOOK_OWNER_CUSTOM=1 };
struct pb_look_meta { char name_utf8[64],short_label[8]; };
struct pb_host_api { int enabled; };
struct pb_clook_reg_entry { int owner_kind; };
static const struct pb_clook_reg_entry *pb_clook_reg_lookup(void *ctx,u32 sel) {
    (void)sel; return ctx;
}
#define pb_look_names_enabled(host) ((host)->enabled)
/* The Python harness supplies a precomputed file digest. */
#define pb_sha256_calc(file,size,digest) do { assert((size)==32); memcpy(digest,file,32); } while(0)
"""

TEST = r"""
int main(void) {
    char text[96];
    const char *ids[]={"looks","look_names_zh","fl23","cine_ei","exposure","custom_sound",
                       "shutter_off","native_english","ftp"};
    const char *titles[]={"自定义外观","外观中文名","胶片 FL2 / FL3","电影曝光指数","视频灵活曝光",
                          "自定义快门声","关机闭帘","原厂英文菜单","文件传输 FTP"};
    for (u32 i=0;i<9;i++) {
        g_apps[i].used=1;
        snprintf(g_apps[i].man.app_id,64,"com.powerbox.%s",ids[i]);
        assert(!strcmp(pb_ui_plugin_title(g_apps+i),titles[i]));
    }
    g_apps[0].running=1;
    g_apps[1].persistent=1;
    g_apps[2].config_mode=PB_MODE_AUTO;
    g_apps[3].config_mode=PB_MODE_DISABLED;
    g_apps[5].persistent=g_apps[5].needs_reboot=1;
    g_apps[9].used=1;
    strcpy(g_apps[9].man.app_id,"com.powerbox.looks.custom");
    strcpy(g_apps[9].man.display_name,"自选工具");
    assert(!strcmp(pb_ui_plugin_title(g_apps+9),"自选工具"));
    g_app_count=10;
    puts(g_pb_page_title);
    for (u32 i=0;i<4;i++) printf("%s    %s\n",pb_menu_row_title(i),pb_menu_row_summary(i));
    puts("");
    assert(!pb_menu_leaf_label(PB_LEAF_MANAGE_STATUS,text,96));
    assert(!strcmp(text,"共 10 项    上下选择插件")); puts(text);
    g_apps[4].quarantined=1; /* Separate fixture for all row status variants. */
    for (u32 i=0;i<10;i++) {
        assert(!pb_menu_leaf_label(PB_MENU_LEAF_APP_BASE+i,text,96)); puts(text);
    }
    assert(!pb_menu_leaf_label(PB_MENU_LEAF_WIFI,text,96));
    assert(!strcmp(text,"无线已关  按确认键开启")); puts(text);
    g_boot_in_progress=1; g_boot_done=2; g_boot_total=10;
    assert(!strcmp(pb_menu_row_summary(0),"加载中 2/10"));
    g_boot_in_progress=0; g_app_count=0;
    assert(!pb_menu_leaf_label(PB_LEAF_MANAGE_STATUS,text,96));
    assert(!strcmp(text,"暂无已安装的插件"));
    assert(pb_menu_leaf_label(PB_MENU_LEAF_APP_BASE,text,96)==-2);

    struct pb_host_api host={0};
    struct pb_clook_reg_entry entry={PB_CLOOK_OWNER_CUSTOM};
    puts("\n外观列表  |  主菜单  |  自定义外观");
    for (u32 i=0;i<8;i++) {
        looks_record_caption(&host,i,&examples[i].meta,examples[i].digest,32);
        const char *list=looks_radio_text(200+i,&entry);
        const char *main_text=looks_main_text(200,300+i,&entry);
        assert(main_text && list && !strcmp(list+4,main_text));
        assert(strstr(main_text,examples[i].meta.name_utf8));
        assert(strstr(main_text,examples[i].meta.short_label));
        if(i==0)assert(!strcmp(list,"01  富士 NC 经典负片"));
        struct item slot={.caption=looks_captions[i]};
        field(&slot,i+1);
        assert(strstr(slot.field_label,"上下选"));
        printf("%s  |  %s  |  %s\n",list,main_text,slot.field_label);
    }
    assert(!looks_radio_text(208,&entry));
    assert(!looks_radio_text(210,&entry));
    assert(!looks_main_text(500,300,&entry));
    assert(!looks_main_text(200,300,NULL));
    struct pb_look_meta meta={"","NC"};
    looks_record_caption(&host,8,&meta,pb_look_builtins[0].sha,32);
    assert(!strcmp(looks_radio_text(208,&entry),"NC"));
    host.enabled=1;
    assert(!strcmp(looks_radio_text(208,&entry),"09  富士经典负片  NC"));
    memset(meta.name_utf8,'X',63);
    strcpy(meta.short_label,"X123");
    looks_record_caption(&host,9,&meta,examples[0].digest,32);
    assert(strlen(looks_radio_text(209,&entry))==73);
    struct item ten={.caption=looks_captions[9]};
    field(&ten,10);
    assert(!strcmp(ten.field_label,"外观 10 X123  上下选"));
    meta.name_utf8[0]=0; meta.short_label[0]=0;
    looks_record_caption(&host,9,&meta,examples[0].digest,32);
    assert(!strcmp(looks_radio_text(209,&entry),"10  C10"));
    return 0;
}
"""


def sample_data(folder):
    samples = []
    for stem in ("01NC", "02CC", "03NN", "04HN", "05LC", "06RP", "07RN", "08BW"):
        data = (folder / (stem + ".pblook")).read_bytes()
        if data[:8] != b"PBLF0001":
            raise ValueError(stem)
        name = data[64:128].split(b"\0")[0]
        code = data[128:136].split(b"\0")[0]
        # Numeric byte arrays keep sample names out of the compiler's syntax.
        def values(raw):
            return "{" + ",".join(map(str, raw)) + "}"
        samples.append("{{%s,%s},%s}" % (values(name), values(code), values(hashlib.sha256(data).digest())))
    return "static const struct {struct pb_look_meta meta;u8 digest[32];} examples[]={\n" + ",\n".join(samples) + "};\n"


def between(text, start, end):
    i = text.index(start)
    return text[i:text.index(end, i)]


def ui_sources(directory):
    source = {}
    for name, expected in FILES.items():
        data = (directory / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != expected["after"]:
            raise ValueError(f"Expected the patched source at {name}")
        source[Path(name).name] = data.decode()
    menu = source["pb_menu_bridge.h"]
    caption = source["pb_look_asset_caption.h"]
    hub = source["pb_looks_caption_hub.h"]
    field = source["lut_editor.inc"]
    # Only the string builders are compiled. No device driver or plugin runtime.
    return "\n".join([
        between(menu, "static const char g_pb_page_title", "static char g_pb_leaf_text"),
        between(menu, "static int pb_menu_app_is_installed", "static const char *pb_menu_uninstall_label"),
        between(menu, "static const char *pb_ui_plugin_title", "static long pb_menu_start_wifi"),
        between(caption, "static const struct { u8 sha[32]", "#endif"),
        hub[hub.index("static struct pb_look_caption looks_captions"):],
        "struct item { struct pb_look_caption caption; char field_label[32]; };",
        "static void field(struct item *si,u32 slot) {",
        between(field, "struct pb_buf fb;\n            jb_init(&fb, si->field_label", "\n        }"),
        "}",
    ])


def main():
    if len(sys.argv) != 3:
        raise SystemExit("python3 test_ui.py PATCHED_UPSTREAM A6700_PBLOOK_DIRECTORY")
    code = C + ui_sources(Path(sys.argv[1])) + sample_data(Path(sys.argv[2])) + TEST
    with tempfile.TemporaryDirectory() as folder:
        binary = Path(folder) / "test"
        for flags in ([], ["-DPB_NATIVE_CONNECTION_PICKER"]):
            subprocess.run(["cc", "-std=c11", "-Wall", "-Werror", *flags, "-x", "c", "-", "-o", binary],
                           input=code, text=True, check=True)
            rows = subprocess.check_output([binary], text=True)
        print(rows, end="")


if __name__ == "__main__":
    main()
