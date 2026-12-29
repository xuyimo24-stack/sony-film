"""Run the patched A6400 label and widget-refresh code against in-memory controls."""
from pathlib import Path
import json
import hashlib
import re
import struct
import subprocess
import sys
import tempfile

BASE = Path(__file__).resolve().parent
src = Path(sys.argv[1])
meta = json.loads((BASE / 'files.json').read_text())
for filename, entry in meta["files"].items():
    if hashlib.sha256((src / filename).read_bytes()).hexdigest() != entry['after']:
        raise ValueError("Unexpected UI source: "+filename)

mods = src / "v5-tab7/mods"
film = (mods/"film_sim_tab7.c").read_text()
core = (src/"v5-tab7/mlv2/core_qemu.c").read_text()


def fn(body, signature):
    start = body.index(signature)
    return body[start:body.index("\n}", start)+2]+"\n"


def number(bits):
    return struct.unpack(">f", bytes.fromhex(bits))[0]


geometry = film.split("SLOT_POS_X[7] = {")[1].split("};")[0]
x = [number(t) for t in re.findall(r"0x([0-9a-f]+)u", geometry)]
widths = [number(re.search(r"SCALE_SET"+key+"_X 0x([a-f0-9]+)", film)[1])*size
          for key, size in (("A",150),("B",115))]*3
assert len(x)==7 and all(abs(x[i+1]-x[i]-74) < .01 for i in range(5))
assert all(x[i+1]-x[i]-widths[i] >= 4.99 for i in range(6))

DEFS = r"""
#include <assert.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#define LANG_ZH_TW 0
#define LANG_ZH_CN 1
#define LANG_EN 2
#define LIVE_N_PRESETS 11u
#define MAX_CUSTOM_LUTS 18u
#define MAX_BELT_SLOTS 19u
#define ml_strcmp strcmp
struct vec2_bits { uint32_t x, y; };
struct live_state {
    unsigned cursor, pack_len, pack_slots[MAX_BELT_SLOTS], custom_cnt, adj_slot, strength;
    unsigned geom_saved;
    struct { struct vec2_bits pos, scale; } orig_g[7];
    int contrast, shadows, sat, highlights, warmth, tint;
    struct { char name[16]; } custom[MAX_CUSTOM_LUTS];
};
struct widget { const char *label; int visible, value, selected; struct vec2_bits pos, scale; };
enum {WID_TITLE_LBL=7, WID_NAME_LBL, WID_PARAM_LBL};
static struct widget w[10];
static int language=1;
static int get_ui_lang(volatile struct live_state *s){return language;}
static void *get_label(void *v,int i){return &w[i];}
static void set_label_utf8(void *p,const char *t){((struct widget *)p)->label=t;}
static void set_disp(void *p,int i){((struct widget *)p)->visible=i;}
static void set_val(void *p,int i){((struct widget *)p)->value=i;}
static void set_focus(void *p,int i){((struct widget *)p)->selected=i;}
static void mock_dim(void *v){}
static void get_slot_widgets(void *v,void **slots){for(int i=0;i<7;i++)slots[i]=&w[i];}
static void apply_7slot_layout(void *v,volatile struct live_state *s){}
typedef void (*set_disp_fn)(void*,int);
typedef void (*btn_set_val_fn)(void*,int);
typedef void (*btn_set_focus_fn)(void*,int);
typedef void (*update_dim_fn)(void*);
#define PLT_SET_DISP_STATE set_disp
#define FN_BTN_SET_VALUE set_val
#define FN_BTN_SET_FOCUS set_focus
#define FN_UPDATE_BELT_DIM mock_dim
typedef void (*set_vec2_fn)(void*,const struct vec2_bits*);
static void set_pos(void *p,const struct vec2_bits *v){((struct widget *)p)->pos=*v;}
static void set_scale(void *p,const struct vec2_bits *v){((struct widget *)p)->scale=*v;}
#define PLT_SET_LOCAL_POS set_pos
#define PLT_SET_LOCAL_SCALE set_scale
"""
TEST = r"""
static void check_redraw_and_restore(void) {
    int view[512]={0};
    struct live_state state={0};
    language=1;
    state.cursor=1;
    state.pack_len=2;
    state.pack_slots[1]=LIVE_N_PRESETS;
    state.custom_cnt=1;

    /* Text setters only receive displayable names, including exact-length UTF-8. */
    const char *valid[]={"123456789012345", "12345华华彩", "单色高反差", "Caf\xc3\xa9", "A\xf0\x9f\x8e\x9e"};
    for (unsigned i=0; i<sizeof(valid)/sizeof(valid[0]); i++) {
        strcpy(state.custom[0].name,valid[i]);
        refresh_lut_ui(view,&state,0);
        assert(!strcmp(w[WID_NAME_LBL].label,valid[i]));
    }
    const char *unreadable[]={"", "X\nY", "\xc0\xb0", "1234567890123\xe4\xb8", "\xed\xa0\x80", "\xf4\x90\x80\x80"};
    const char *fallback[]={"卡內濾鏡","卡内滤镜","SD LUT"};
    for (int lang=0; lang<3; lang++) {
        language=lang;
        for (unsigned i=0; i<sizeof(unreadable)/sizeof(unreadable[0]); i++) {
            strcpy(state.custom[0].name,unreadable[i]);
            refresh_lut_ui(view,&state,0);
            assert(!strcmp(w[WID_NAME_LBL].label,fallback[lang]));
            assert(!strcmp(state.custom[0].name,unreadable[i]));
        }
    }
    language=1;
    memset(state.custom[0].name,'x',sizeof(state.custom[0].name));
    refresh_lut_ui(view,&state,0);
    assert(!strcmp(w[WID_NAME_LBL].label,"卡内滤镜"));

    state.pack_len=0;
    state.pack_slots[0]=1;
    state.adj_slot=3;
    refresh_lut_ui(view,&state,0);
    assert(!strcmp(w[WID_NAME_LBL].label,"暂无滤镜"));
    assert(!w[WID_PARAM_LBL].visible && !w[2].selected);
    assert(state.adj_slot==3 && state.pack_slots[0]==1);

    state.pack_len=2;
    state.adj_slot=255;
    refresh_lut_ui(view,&state,0);
    assert(!strcmp(w[WID_TITLE_LBL].label,"胶片模拟"));
    assert(!strcmp(w[WID_PARAM_LBL].label,"上下选片  右键微调"));
    assert(state.adj_slot==255);

    state.adj_slot=1;
    state.contrast=4;
    state.strength=4;
    refresh_lut_ui(view,&state,0);
    assert(w[0].selected && w[0].value==0);
    assert(!strcmp(w[WID_PARAM_LBL].label,"对比度   0"));
    assert(!strcmp(w[6].label,"100%"));
    assert(state.contrast==4 && state.strength==4);

    state.adj_slot=7;
    refresh_lut_ui(view,&state,0);
    assert(!strcmp(w[6].label,"[100%]"));
    assert(!strcmp(w[WID_PARAM_LBL].label,"强度  100%"));

    state.orig_g[0].pos.x=2;
    state.orig_g[0].scale.x=3;
    state.geom_saved=1;
    restore_7slot_layout(view,&state);
    assert(!w[WID_PARAM_LBL].visible && !w[6].visible);
    assert(!strcmp(w[WID_TITLE_LBL].label,"创意风格"));
    assert(w[0].pos.x==2 && w[0].scale.x==3 && !state.geom_saved);
    refresh_lut_ui(view,&state,0);
    assert(w[WID_PARAM_LBL].visible);
    restore_7slot_layout(view,&state);
    assert(!w[WID_PARAM_LBL].visible);
    printf("PASS card-name, empty-menu, stale-focus and layout-restore regressions\n");
}

int main(void) {
    int mock_view[512]={0};
    struct live_state s={0};
    s.pack_len=12;
    s.custom_cnt=1;
    strcpy(s.custom[0].name,"NC经典负片");
    for(int i=0;i<12;i++)s.pack_slots[i]=i;
    int checks=0;
    for(int l=0;l<3;l++) for(int i=0;i<12;i++) for(int adj=0;adj<=7;adj++)
    for(int v=-3;v<=3;v++) for(int strength=0;strength<4;strength++) {
        language=l; s.cursor=i; s.adj_slot=adj; s.strength=strength;
        s.contrast=s.shadows=s.sat=s.highlights=s.warmth=s.tint=v;
        refresh_lut_ui(mock_view,&s,1);
        const char *name=w[WID_NAME_LBL].label;
        if(i==11) assert(strcmp(name,"NC经典负片")==0);
        else assert(!strcmp(name,tr_text(BADGES_ZH[i],l)));
        for(int k=0;k<6;k++){
            assert(w[k].value==v && w[k].selected==(adj==k+1));
            assert(w[k].visible);
        }
        assert(w[6].visible && (w[6].label[0]=='[')==(adj==7));
        assert(w[WID_PARAM_LBL].visible==(l==1 || adj!=0));
        if(l==1) {
            char title[32], value[16];
            if(adj) snprintf(title,sizeof(title),"微调  %d/7",adj);
            else strcpy(title,"胶片模拟");
            assert(!strcmp(w[WID_TITLE_LBL].label,title));
            if(adj==7) snprintf(value,sizeof(value),"%d%%",100-25*strength);
            else if(adj) snprintf(value,sizeof(value),"%+d",v);
            else strcpy(value,"右键微调");
            if(v==0 && adj && adj!=7)strcpy(value,"   0");
            assert(strstr(w[WID_PARAM_LBL].label,value));
            assert(strlen(w[WID_PARAM_LBL].label)<32);
        }
        checks++;
    }
    assert(!strcmp(tr_text("膠片模擬 LUT",1),"胶片模拟"));
    assert(!strcmp(tr_text("載入 SD LUT 包",1),"存储卡滤镜"));
    assert(!strcmp(tr_text("自定风格",1),"自定风格"));
    language=1;
    s.cursor=11; s.contrast=2; s.strength=1;
    for(unsigned a=0;a<8;a++) {
        s.adj_slot=a; refresh_lut_ui(mock_view,&s,0);
        printf("%s | %s | %s\n", w[7].label,w[8].label,w[9].label);
    }
    check_redraw_and_restore();
    printf("PASS %d widget states\n",checks);
    return 0;
}
"""
snippets = [
    fn(core, "static const char *tr_text("),
    fn(film, "static uint32_t current_preset_idx("),
    film[film.index("static const char BADGES_ZH["):film.index("static void update_status(")],
    film[film.index("static const char PARAM_NAMES["):film.index("static void refresh_lut_ui(")],
    fn(film, "static void restore_7slot_layout("),
    fn(film, "static void refresh_lut_ui("),
]
with tempfile.TemporaryDirectory() as tmp:
    f = Path(tmp)/"test.c"
    f.write_text(DEFS + "\n".join(snippets) + TEST, encoding="utf-8")
    exe = f.with_suffix("")
    subprocess.run(["cc", "-std=c11", "-O2", "-Wall", "-Werror",
                    "-I", mods, f, "-o", exe], check=True)
    subprocess.run([exe],check=True)
