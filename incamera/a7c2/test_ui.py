"""Compile only the pinned Live Menu drawing functions with a mock RGB surface."""
from pathlib import Path
import hashlib, json, re, subprocess, sys, tempfile

HERE = Path(__file__).resolve().parent
root = Path(sys.argv[1]).resolve()
for name, info in json.loads((HERE / "files.json").read_text())["files"].items():
    if hashlib.sha256((root / name).read_bytes()).hexdigest() != info["after"]:
        raise ValueError("Unexpected UI source: " + name)
folder = root / "modules/menu_ui"
src = (folder / "pilot_menu_ui_a7c2_live.c").read_text()


def section(first, last):
    a = src.index(first)
    return src[a:src.index(last, a)] + "\n"


def function(name):
    start = re.search(r'^static [^\n]+\b' + name + r'\([^;{}]*?\)\s*\{', src, re.M).start()
    return src[start:src.index("\n}", start) + 2] + "\n"


code = r"""
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <assert.h>
enum { PILOT_UI_LANG_EN, PILOT_UI_LANG_ZH };
static int g_screen_w=640, g_screen_h=480;
static const char *g_mod_names[]={"pilot_canvas.so","pilot_a7c2_open_gate.so","pilot_menu_ui.so"};
static const int g_mod_count=3;
static struct { const char *version_string; } api = {"1.0"}, *g_api=&api;
typedef struct { int sprite, broken, n; } LiveCanvas;
static LiveCanvas g_canvas={1,0,0};
static unsigned char rgb[600][800][3];
static void live_canvas_begin(LiveCanvas *c) { c->n=0; }
static void live_canvas_rect(LiveCanvas *c, int x,int y,int w,int h, uint32_t rgba) {
    assert(x>=0 && y>=0 && w>0 && h>0 && x+w<=g_screen_w && y+h<=g_screen_h);
    assert(++c->n<=12000);
    for(int j=y; j<y+h; j++) for(int i=x; i<x+w; i++) {
        rgb[j][i][0] = rgba>>16; rgb[j][i][1] = rgba>>8; rgb[j][i][2] = rgba;
    }
}
static void live_canvas_commit(LiveCanvas *c) {(void)c;}
static void live_sync_texts(void){}
"""
for key in ("LIVE_NAME_MAX","LIVE_DESC_MAX","LIVE_LEFT_VISIBLE","LIVE_RIGHT_VISIBLE",
            "LIVE_POPUP_VISIBLE","LIVE_CHOICE_MAX","LIVE_FONT_LEVEL_COUNT"):
    code += re.search(r'^#define '+key+r'\s+\d+u?$', src, re.M)[0] + '\n'
code += section('typedef struct {\n    uint32_t cp;', '#include "film_menu_zh.h"')
code += '#include "film_menu_zh.h"\n'
code += section("static int g_menu_lang =", "static const uint8_t k_font_sizes")
code += section("typedef struct {\n    const char *brand;", "static const LiveStrings *live_str")
code += function("live_str")
code += section('typedef struct {\n    char label[48];', '} LiveView;') + '} LiveView;\n'
for name in ('live_clean_text', 'film_menu_caption', 'live_module_display_name'):
    code += function(name)
code += section('#define LIVE_TEXT_SLOTS', '/* Defined in the host section')
for name in ('live_clampi','live_text_add', 'live_find_glyph', 'live_render_bitmap_text'):
    code += function(name)
code += section('typedef struct {\n    int W, H;', 'static void live_render(const LiveView *v, int W, int H)\n{')
code += function('live_render')
code += r"""
static void check_frame(LiveView *v, const char *type) {
    live_render(v, g_screen_w,g_screen_h);
    assert(g_bcmd_count<56 && g_tcmd_count<56);
    assert(live_left_visible_now()>=4 && live_right_visible_now()>=4);
    for(int i=0;i<g_bcmd_count;i++){
        const LiveBmpCmd *item=&g_bcmd[i];
        const unsigned char *p=(const unsigned char *)item->text;
        int width=0;
        while(*p){
            unsigned cp=*p++;
            if(cp>=128){
                int n=cp<224?1:2;
                cp &= n==1?31:15;
                while(n--){assert((*p&192)==128);cp=(cp<<6)|(*p++&63);}
            }
            const LiveZhGlyph *glyph=live_find_glyph(cp);
            assert(glyph);
            width+=glyph->adv;
        }
        if(width>item->w) fprintf(stderr,"%s: %d > %d\n",item->text,width,item->w);
        assert(width<=item->w);
        assert(item->x+width<=live_logical_w() && item->y+18<=live_logical_h());
    }
    if(getenv("SAVE_PPM") && g_screen_w==640 && g_font_level==0){
        /* Approximate native ASCII with the same bitmap face for the preview. */
        g_bcmd_count=0;
        for(int i=0;i<g_tcmd_count;i++){
            LiveTextCmd *t=&g_tcmd[i];
            live_bitmap_text_add(t->x,t->y+(t->h-18)/2,t->w,t->h,t->text);
        }
        live_render_bitmap_text(&g_canvas);
        char file[80];snprintf(file,sizeof(file),"%s.ppm",type);
        FILE *p=fopen(file,"wb");assert(p);fprintf(p,"P6\n640 480\n255\n");
        for(int y=0;y<480;y++)fwrite(rgb[y],3,640,p);
        fclose(p);
    }
}
int main(void){
    assert(g_menu_lang==PILOT_UI_LANG_ZH);
    assert(!strcmp(film_menu_caption("Scope Mode"),"示波器模式"));
    assert(!strcmp(film_menu_caption("third party"),"third party"));
    g_menu_lang=PILOT_UI_LANG_EN;
    assert(!strcmp(film_menu_caption("Scope Mode"),"Scope Mode"));
    g_menu_lang=PILOT_UI_LANG_ZH;
    for(int w=640;w<=800;w+=160)for(int level=0;level<3;level++){
        g_screen_w=w;g_screen_h=w*3/4;g_font_level=level;
        LiveView v={0};v.open=1;v.right_is_pilot=1;v.left_total=4;v.right_cursor=1;v.focus=1;
        strcpy(v.left[0],live_str()->brand);
        for(int i=0;i<3;i++)live_module_display_name(g_mod_names[i],v.left[1+i],64);
        assert(!strcmp(v.left[1],"取景辅助"));
        strcpy(v.right_desc,live_str()->tagline);
        check_frame(&v,"display");
        v.right_is_pilot=0;v.left_cursor=1;v.right_total=4;v.right_desc[0]=0;
        strcpy(v.right_title,v.left[1]);
        strcpy(v.rows[0].label,live_str()->enabled);strcpy(v.rows[0].value,live_str()->on);
        strcpy(v.rows[1].label,"Scope Mode");strcpy(v.rows[1].value,"Waveform");
        strcpy(v.rows[2].label,"False Color");strcpy(v.rows[2].value,"Off");
        strcpy(v.rows[3].label,"WB Calib");strcpy(v.rows[3].value,">");
        check_frame(&v,"settings");
        v.popup=1;v.popup_total=3;v.popup_cursor=1;v.popup_current=0;
        strcpy(v.popup_title,live_str()->font_size);
        for(int i=0;i<3;i++)strcpy(v.popup_rows[i],live_str()->font_levels[i]);
        check_frame(&v,"popup");
        v.popup_total=12;v.popup_top=2;v.popup_cursor=5;v.popup_current=6;
        for(int i=0;i<8;i++)strcpy(v.popup_rows[i],"示波器模式");
        check_frame(&v,"scroll");
    }
    printf("24 UI frames checked, %zu bitmap glyphs\n", LIVE_ZH_GLYPH_COUNT);
}
"""
with tempfile.TemporaryDirectory() as tmp:
    harness = Path(tmp) / 'test.c'
    test = Path(tmp) / 'test'
    harness.write_text(code)
    subprocess.run(['cc', '-std=c11', '-I', folder, harness, '-o', test], check=True)
    subprocess.run([test], check=True)
