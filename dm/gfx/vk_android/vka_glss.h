// SWITCHU: the OpenGL side of a saved state (hle_savestate.c, docs/reference/savestates.md), for titles that draw their whole frame in OpenGL ES (vka_gl.c, which includes this).
// Such a game's textures, buffers, programs and the context's settings live in the phone's driver. vka_gl_ss_save reads them all out, vka_gl_ss_load deletes what the context has and makes
// the state's again, under the same names: both run on the thread the game's context is current on, held in the middle of the game's code (dm_ss_call, hle_thread.c).
//   names      the driver takes a texture, buffer, renderbuffer or framebuffer name that is bound without having been generated, as OpenGL ES allows; vertex arrays, samplers, queries and
//              the programs and shaders (one set of names) have to be generated, and it gives out the lowest free one, so they are made in order and the ones not wanted go again
//   textures   read through a framebuffer; compressed ones copied into integer texels of the same size first; luminance / alpha ones drawn. Put back from memory
//   programs   the driver's own binary, which keeps the uniforms' places, and every uniform's value
//   handles    what the game holds of EGL (display, configurations, contexts, surfaces) and its syncs are addresses of tables of vka_gl.c, which lie at the same address in every run
// Not in a state: what depth and integer textures, multisampled ones and renderbuffers hold (a game clears those each frame), queries' results, a buffer that is mapped (the state waits for it)
#include "../../host/hle_savestate.h"
#define gl_(name) ({ static __typeof__(&name) f_; if (!f_) f_ = (__typeof__(&name))sym(#name); f_; })
typedef struct { uint8_t *d; size_t n, cap, at; int bad; } gbuf_t;
static void *gb_room(gbuf_t *b, size_t n) {
    if (b->bad) return NULL;
    if (b->n + n > b->cap) { size_t c = b->cap ? b->cap : 1 << 20; while (c < b->n + n) c *= 2; uint8_t *q = realloc(b->d, c); if (!q) { b->bad = 1; return NULL; } b->d = q; b->cap = c; }
    void *p = b->d + b->n; b->n += n; return p;
}
static void gb_put(gbuf_t *b, const void *p, size_t n) { void *q = gb_room(b, n); if (q && n) memcpy(q, p, n); }
static void gb_i(gbuf_t *b, int64_t v) { gb_put(b, &v, 8); }
static const void *gb_at(gbuf_t *b, size_t n) { if (b->bad || n > b->n - b->at) { b->bad = 1; return NULL; } const void *p = b->d + b->at; b->at += n; return p; }
static int64_t gb_g(gbuf_t *b) { int64_t v = 0; const void *p = gb_at(b, 8); if (p) memcpy(&v, p, 8); return v; }
static void gb_get(gbuf_t *b, void *o, size_t n) { const void *p = gb_at(b, n); if (p) memcpy(o, p, n); else memset(o, 0, n); }
static int geti(GLenum p) { GLint v = 0; gl_(glGetIntegerv)(p, &v); return v; }
static void gl_clear_err(void) { for (int i = 0; i < 16 && gl_(glGetError)(); i++) ; }

// ---------- The context's settings ----------
static const GLenum k_ttgt[] = {GL_TEXTURE_2D, GL_TEXTURE_CUBE_MAP, GL_TEXTURE_2D_ARRAY, GL_TEXTURE_3D, GL_TEXTURE_2D_MULTISAMPLE, GL_TEXTURE_CUBE_MAP_ARRAY, 0x8D65 /* EXTERNAL_OES */, GL_TEXTURE_BUFFER};
static const GLenum k_tbnd[] = {GL_TEXTURE_BINDING_2D, GL_TEXTURE_BINDING_CUBE_MAP, GL_TEXTURE_BINDING_2D_ARRAY, GL_TEXTURE_BINDING_3D, GL_TEXTURE_BINDING_2D_MULTISAMPLE, GL_TEXTURE_BINDING_CUBE_MAP_ARRAY, 0x8D67, GL_TEXTURE_BINDING_BUFFER};
enum { NTT = 8, MAXU = 96, MAXUBO = 96, MAXSSBO = 32, MAXATT = 16 };
static const GLenum k_bt[] = {GL_ARRAY_BUFFER, GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, GL_PIXEL_PACK_BUFFER, GL_PIXEL_UNPACK_BUFFER, GL_UNIFORM_BUFFER, GL_SHADER_STORAGE_BUFFER, GL_DRAW_INDIRECT_BUFFER, GL_DISPATCH_INDIRECT_BUFFER};
static const GLenum k_bb[] = {GL_ARRAY_BUFFER_BINDING, GL_COPY_READ_BUFFER_BINDING, GL_COPY_WRITE_BUFFER_BINDING, GL_PIXEL_PACK_BUFFER_BINDING, GL_PIXEL_UNPACK_BUFFER_BINDING, GL_UNIFORM_BUFFER_BINDING, GL_SHADER_STORAGE_BUFFER_BINDING, GL_DRAW_INDIRECT_BUFFER_BINDING, GL_DISPATCH_INDIRECT_BUFFER_BINDING};
static const GLenum k_en[] = {GL_BLEND, GL_CULL_FACE, GL_DEPTH_TEST, GL_DITHER, GL_POLYGON_OFFSET_FILL, GL_SAMPLE_ALPHA_TO_COVERAGE, GL_SAMPLE_COVERAGE, GL_SCISSOR_TEST, GL_STENCIL_TEST, GL_PRIMITIVE_RESTART_FIXED_INDEX, GL_RASTERIZER_DISCARD};
static const GLenum k_ps[] = {GL_UNPACK_ALIGNMENT, GL_UNPACK_ROW_LENGTH, GL_UNPACK_IMAGE_HEIGHT, GL_UNPACK_SKIP_PIXELS, GL_UNPACK_SKIP_ROWS, GL_UNPACK_SKIP_IMAGES, GL_PACK_ALIGNMENT, GL_PACK_ROW_LENGTH, GL_PACK_SKIP_PIXELS, GL_PACK_SKIP_ROWS};
typedef struct {
    int nu, nubo, nssbo, natt; GLint active, tex[MAXU][NTT], samp[MAXU], prog, dfb, rfb, rb, vao, buf[9]; struct { GLint b; int64_t o, n; } ubo[MAXUBO], ssbo[MAXSSBO];
    GLint vp[4], sc[4], ps[10], blend[6], cull, front, depthf, dmask, st[2][7], cstencil, hint, hintd; GLfloat genv[MAXATT][4]; GLboolean en[11], cmask[4], sinv; GLfloat bcol[4], drange[2], ccol[4], cdepth, lw, po[2], scov;
} gctx_t;
static void ctx_get(gctx_t *c) {
    memset(c, 0, sizeof *c);
    c->nu = geti(GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS); if (c->nu > MAXU) c->nu = MAXU;
    c->nubo = geti(GL_MAX_UNIFORM_BUFFER_BINDINGS); if (c->nubo > MAXUBO) c->nubo = MAXUBO;
    c->nssbo = geti(GL_MAX_SHADER_STORAGE_BUFFER_BINDINGS); if (c->nssbo > MAXSSBO) c->nssbo = MAXSSBO;
    c->natt = geti(GL_MAX_VERTEX_ATTRIBS); if (c->natt > MAXATT) c->natt = MAXATT;
    c->active = geti(GL_ACTIVE_TEXTURE);
    for (int u = 0; u < c->nu; u++) { gl_(glActiveTexture)(GL_TEXTURE0 + (GLenum)u); for (int t = 0; t < NTT; t++) c->tex[u][t] = geti(k_tbnd[t]); c->samp[u] = geti(GL_SAMPLER_BINDING); }
    gl_(glActiveTexture)((GLenum)c->active);
    c->prog = geti(GL_CURRENT_PROGRAM); c->dfb = geti(GL_DRAW_FRAMEBUFFER_BINDING); c->rfb = geti(GL_READ_FRAMEBUFFER_BINDING); c->rb = geti(GL_RENDERBUFFER_BINDING); c->vao = geti(GL_VERTEX_ARRAY_BINDING);
    for (int i = 0; i < 9; i++) c->buf[i] = geti(k_bb[i]);
    for (int i = 0; i < c->nubo; i++) {
        GLint64 a = 0, b = 0; gl_(glGetIntegeri_v)(GL_UNIFORM_BUFFER_BINDING, (GLuint)i, &c->ubo[i].b);
        gl_(glGetInteger64i_v)(GL_UNIFORM_BUFFER_START, (GLuint)i, &a); gl_(glGetInteger64i_v)(GL_UNIFORM_BUFFER_SIZE, (GLuint)i, &b); c->ubo[i].o = a; c->ubo[i].n = b;
    }
    for (int i = 0; i < c->nssbo; i++) {
        GLint64 a = 0, b = 0; gl_(glGetIntegeri_v)(GL_SHADER_STORAGE_BUFFER_BINDING, (GLuint)i, &c->ssbo[i].b);
        gl_(glGetInteger64i_v)(GL_SHADER_STORAGE_BUFFER_START, (GLuint)i, &a); gl_(glGetInteger64i_v)(GL_SHADER_STORAGE_BUFFER_SIZE, (GLuint)i, &b); c->ssbo[i].o = a; c->ssbo[i].n = b;
    }
    gl_(glGetIntegerv)(GL_VIEWPORT, c->vp); gl_(glGetIntegerv)(GL_SCISSOR_BOX, c->sc);
    for (int i = 0; i < 10; i++) c->ps[i] = geti(k_ps[i]);
    for (int i = 0; i < 11; i++) c->en[i] = gl_(glIsEnabled)(k_en[i]);
    static const GLenum bl[6] = {GL_BLEND_EQUATION_RGB, GL_BLEND_EQUATION_ALPHA, GL_BLEND_SRC_RGB, GL_BLEND_DST_RGB, GL_BLEND_SRC_ALPHA, GL_BLEND_DST_ALPHA}; for (int i = 0; i < 6; i++) c->blend[i] = geti(bl[i]);
    c->cull = geti(GL_CULL_FACE_MODE); c->front = geti(GL_FRONT_FACE); c->depthf = geti(GL_DEPTH_FUNC); c->dmask = geti(GL_DEPTH_WRITEMASK); c->cstencil = geti(GL_STENCIL_CLEAR_VALUE);
    c->hint = geti(GL_GENERATE_MIPMAP_HINT); c->hintd = geti(GL_FRAGMENT_SHADER_DERIVATIVE_HINT);
    static const GLenum sf[2][7] = {{GL_STENCIL_FUNC, GL_STENCIL_REF, GL_STENCIL_VALUE_MASK, GL_STENCIL_WRITEMASK, GL_STENCIL_FAIL, GL_STENCIL_PASS_DEPTH_FAIL, GL_STENCIL_PASS_DEPTH_PASS},
        {GL_STENCIL_BACK_FUNC, GL_STENCIL_BACK_REF, GL_STENCIL_BACK_VALUE_MASK, GL_STENCIL_BACK_WRITEMASK, GL_STENCIL_BACK_FAIL, GL_STENCIL_BACK_PASS_DEPTH_FAIL, GL_STENCIL_BACK_PASS_DEPTH_PASS}};
    for (int s = 0; s < 2; s++) for (int i = 0; i < 7; i++) c->st[s][i] = geti(sf[s][i]);
    gl_(glGetBooleanv)(GL_COLOR_WRITEMASK, c->cmask); gl_(glGetBooleanv)(GL_SAMPLE_COVERAGE_INVERT, &c->sinv); gl_(glGetFloatv)(GL_BLEND_COLOR, c->bcol); gl_(glGetFloatv)(GL_DEPTH_RANGE, c->drange);
    gl_(glGetFloatv)(GL_COLOR_CLEAR_VALUE, c->ccol); gl_(glGetFloatv)(GL_DEPTH_CLEAR_VALUE, &c->cdepth); gl_(glGetFloatv)(GL_LINE_WIDTH, &c->lw);
    gl_(glGetFloatv)(GL_POLYGON_OFFSET_FACTOR, &c->po[0]); gl_(glGetFloatv)(GL_POLYGON_OFFSET_UNITS, &c->po[1]); gl_(glGetFloatv)(GL_SAMPLE_COVERAGE_VALUE, &c->scov);
    for (int i = 0; i < c->natt; i++) gl_(glGetVertexAttribfv)((GLuint)i, GL_CURRENT_VERTEX_ATTRIB, c->genv[i]);
    gl_clear_err();
}
static void ctx_set(const gctx_t *c) {
    for (int u = 0; u < c->nu; u++) { gl_(glActiveTexture)(GL_TEXTURE0 + (GLenum)u); for (int t = 0; t < NTT; t++) gl_(glBindTexture)(k_ttgt[t], (GLuint)c->tex[u][t]); gl_(glBindSampler)((GLuint)u, (GLuint)c->samp[u]); }
    gl_(glActiveTexture)((GLenum)c->active);
    gl_(glUseProgram)((GLuint)c->prog); gl_(glBindFramebuffer)(GL_DRAW_FRAMEBUFFER, (GLuint)c->dfb); gl_(glBindFramebuffer)(GL_READ_FRAMEBUFFER, (GLuint)c->rfb); gl_(glBindRenderbuffer)(GL_RENDERBUFFER, (GLuint)c->rb);
    gl_(glBindVertexArray)((GLuint)c->vao);
    for (int i = 0; i < c->nubo; i++)
        if (!c->ubo[i].b || !c->ubo[i].n) gl_(glBindBufferBase)(GL_UNIFORM_BUFFER, (GLuint)i, (GLuint)c->ubo[i].b); else gl_(glBindBufferRange)(GL_UNIFORM_BUFFER, (GLuint)i, (GLuint)c->ubo[i].b, (GLintptr)c->ubo[i].o, (GLsizeiptr)c->ubo[i].n);
    for (int i = 0; i < c->nssbo; i++)
        if (!c->ssbo[i].b || !c->ssbo[i].n) gl_(glBindBufferBase)(GL_SHADER_STORAGE_BUFFER, (GLuint)i, (GLuint)c->ssbo[i].b); else gl_(glBindBufferRange)(GL_SHADER_STORAGE_BUFFER, (GLuint)i, (GLuint)c->ssbo[i].b, (GLintptr)c->ssbo[i].o, (GLsizeiptr)c->ssbo[i].n);
    for (int i = 0; i < 9; i++) gl_(glBindBuffer)(k_bt[i], (GLuint)c->buf[i]);
    gl_(glViewport)(c->vp[0], c->vp[1], c->vp[2], c->vp[3]); gl_(glScissor)(c->sc[0], c->sc[1], c->sc[2], c->sc[3]);
    for (int i = 0; i < 10; i++) gl_(glPixelStorei)(k_ps[i], c->ps[i]);
    for (int i = 0; i < 11; i++) if (c->en[i]) gl_(glEnable)(k_en[i]); else gl_(glDisable)(k_en[i]);
    gl_(glBlendEquationSeparate)((GLenum)c->blend[0], (GLenum)c->blend[1]); gl_(glBlendFuncSeparate)((GLenum)c->blend[2], (GLenum)c->blend[3], (GLenum)c->blend[4], (GLenum)c->blend[5]);
    gl_(glBlendColor)(c->bcol[0], c->bcol[1], c->bcol[2], c->bcol[3]);
    gl_(glCullFace)((GLenum)c->cull); gl_(glFrontFace)((GLenum)c->front); gl_(glDepthFunc)((GLenum)c->depthf); gl_(glDepthMask)((GLboolean)c->dmask); gl_(glDepthRangef)(c->drange[0], c->drange[1]);
    gl_(glColorMask)(c->cmask[0], c->cmask[1], c->cmask[2], c->cmask[3]);
    gl_(glClearColor)(c->ccol[0], c->ccol[1], c->ccol[2], c->ccol[3]); gl_(glClearDepthf)(c->cdepth); gl_(glClearStencil)(c->cstencil);
    gl_(glHint)(GL_GENERATE_MIPMAP_HINT, (GLenum)c->hint); gl_(glHint)(GL_FRAGMENT_SHADER_DERIVATIVE_HINT, (GLenum)c->hintd);
    for (int s = 0; s < 2; s++) {
        GLenum f = s ? GL_BACK : GL_FRONT; const GLint *v = c->st[s];
        gl_(glStencilFuncSeparate)(f, (GLenum)v[0], v[1], (GLuint)v[2]); gl_(glStencilMaskSeparate)(f, (GLuint)v[3]); gl_(glStencilOpSeparate)(f, (GLenum)v[4], (GLenum)v[5], (GLenum)v[6]);
    }
    gl_(glLineWidth)(c->lw); gl_(glPolygonOffset)(c->po[0], c->po[1]); gl_(glSampleCoverage)(c->scov, c->sinv);
    for (int i = 0; i < c->natt; i++) gl_(glVertexAttrib4fv)((GLuint)i, c->genv[i]);
    gl_clear_err();
}
static void ctx_plain(void) {   // what the work below needs of the settings
    static const GLint ps[10] = {1, 0, 0, 0, 0, 0, 1, 0, 0, 0}; for (int i = 0; i < 10; i++) gl_(glPixelStorei)(k_ps[i], ps[i]);
    for (int i = 0; i < 9; i++) gl_(glBindBuffer)(k_bt[i], 0);
    for (int i = 0; i < 11; i++) gl_(glDisable)(k_en[i]);
    gl_(glColorMask)(1, 1, 1, 1); gl_(glActiveTexture)(GL_TEXTURE0); gl_(glBindSampler)(0, 0); gl_clear_err();
}

// ---------- Textures ----------
typedef struct { GLenum up, uf, ut; int ch, how; } gfmt_t;   // how it is put back (internal format, format, type), channels (negative: not the first ones of RGBA in order), and:
enum { H_NONE /* not read */, H_U8, H_565, H_4444, H_5551, H_2101010, H_F32, H_COPY8 /* copied into RGBA8 first (sRGB) */, H_DRAW /* drawn into RGBA8 */, H_BC };
static int bc_of(GLenum f, int *bw, int *bh) {   // → bytes a block of a compressed format; 0: not one
    static const uint8_t aw[14][2] = {{4, 4}, {5, 4}, {5, 5}, {6, 5}, {6, 6}, {8, 5}, {8, 6}, {8, 8}, {10, 5}, {10, 6}, {10, 8}, {10, 10}, {12, 10}, {12, 12}}; *bw = *bh = 4;
    if (f >= 0x93B0 && f <= 0x93BD) { *bw = aw[f - 0x93B0][0]; *bh = aw[f - 0x93B0][1]; return 16; }
    if (f >= 0x93D0 && f <= 0x93DD) { *bw = aw[f - 0x93D0][0]; *bh = aw[f - 0x93D0][1]; return 16; }
    switch (f) {
        case 0x83F0: case 0x83F1: case 0x8C4C: case 0x8C4D: case 0x8DBB: case 0x8DBC: case 0x9270: case 0x9271: case 0x9274: case 0x9275: case 0x9276: case 0x9277: case 0x8D64: return 8;
        case 0x83F2: case 0x83F3: case 0x8C4E: case 0x8C4F: case 0x8DBD: case 0x8DBE: case 0x9272: case 0x9273: case 0x9278: case 0x9279: case 0x8E8C: case 0x8E8D: case 0x8E8E: case 0x8E8F: return 16;
    }
    return 0;
}
static gfmt_t fmt_of(GLenum f, int rbits) {
    int bw, bh; if (bc_of(f, &bw, &bh)) return (gfmt_t){f, 0, 0, 0, H_BC};
    switch (f) {
        case GL_RGBA: return rbits == 4 ? (gfmt_t){f, GL_RGBA, GL_UNSIGNED_SHORT_4_4_4_4, 4, H_4444} : rbits == 5 ? (gfmt_t){f, GL_RGBA, GL_UNSIGNED_SHORT_5_5_5_1, 4, H_5551} : (gfmt_t){f, GL_RGBA, GL_UNSIGNED_BYTE, 4, H_U8};
        case GL_RGB: return rbits == 5 ? (gfmt_t){f, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, 3, H_565} : (gfmt_t){f, GL_RGB, GL_UNSIGNED_BYTE, 3, H_U8};
        case GL_RGBA8: case GL_RGBA4: case GL_RGB5_A1: return (gfmt_t){f, GL_RGBA, GL_UNSIGNED_BYTE, 4, H_U8};
        case GL_RGB8: case GL_RGB565: return (gfmt_t){f, GL_RGB, GL_UNSIGNED_BYTE, 3, H_U8};
        case GL_RG8: return (gfmt_t){f, GL_RG, GL_UNSIGNED_BYTE, 2, H_U8};
        case GL_R8: return (gfmt_t){f, GL_RED, GL_UNSIGNED_BYTE, 1, H_U8};
        case GL_BGRA_EXT: case 0x93A1 /* BGRA8 */: return (gfmt_t){f, GL_BGRA_EXT, GL_UNSIGNED_BYTE, -4, H_U8};
        case GL_SRGB8_ALPHA8: return (gfmt_t){f, GL_RGBA, GL_UNSIGNED_BYTE, 4, H_COPY8};
        case GL_RGB10_A2: return (gfmt_t){f, GL_RGBA, GL_UNSIGNED_INT_2_10_10_10_REV, 4, H_2101010};
        case GL_RGBA16F: case GL_RGBA32F: return (gfmt_t){f, GL_RGBA, GL_FLOAT, 4, H_F32};
        case GL_RG16F: case GL_RG32F: return (gfmt_t){f, GL_RG, GL_FLOAT, 2, H_F32};
        case GL_R16F: case GL_R32F: return (gfmt_t){f, GL_RED, GL_FLOAT, 1, H_F32};
        case GL_R11F_G11F_B10F: return (gfmt_t){f, GL_RGB, GL_FLOAT, 3, H_F32};
        case GL_LUMINANCE: return (gfmt_t){f, f, GL_UNSIGNED_BYTE, 1, H_DRAW};
        case GL_ALPHA: return (gfmt_t){f, f, GL_UNSIGNED_BYTE, -1, H_DRAW};
        case GL_LUMINANCE_ALPHA: return (gfmt_t){f, f, GL_UNSIGNED_BYTE, -2, H_DRAW};
        case GL_DEPTH_COMPONENT16: case GL_DEPTH_COMPONENT: return (gfmt_t){f, GL_DEPTH_COMPONENT, GL_UNSIGNED_SHORT, 2, H_NONE};
        case GL_DEPTH_COMPONENT24: return (gfmt_t){f, GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, 4, H_NONE};
        case GL_DEPTH_COMPONENT32F: return (gfmt_t){f, GL_DEPTH_COMPONENT, GL_FLOAT, 4, H_NONE};
        case GL_DEPTH24_STENCIL8: case GL_DEPTH_STENCIL: return (gfmt_t){f, GL_DEPTH_STENCIL, GL_UNSIGNED_INT_24_8, 4, H_NONE};
        case GL_DEPTH32F_STENCIL8: return (gfmt_t){f, GL_DEPTH_STENCIL, GL_FLOAT_32_UNSIGNED_INT_24_8_REV, 8, H_NONE};
        case GL_R8UI: return (gfmt_t){f, GL_RED_INTEGER, GL_UNSIGNED_BYTE, 1, H_NONE};
        case GL_R32UI: return (gfmt_t){f, GL_RED_INTEGER, GL_UNSIGNED_INT, 4, H_NONE};
        case GL_R32I: return (gfmt_t){f, GL_RED_INTEGER, GL_INT, 4, H_NONE};
        case GL_RGBA8UI: return (gfmt_t){f, GL_RGBA_INTEGER, GL_UNSIGNED_BYTE, 4, H_NONE};
        case GL_RGBA16UI: return (gfmt_t){f, GL_RGBA_INTEGER, GL_UNSIGNED_SHORT, 8, H_NONE};
        case GL_RGBA32UI: return (gfmt_t){f, GL_RGBA_INTEGER, GL_UNSIGNED_INT, 16, H_NONE};
    }
    return (gfmt_t){0};
}
static size_t fmt_bytes(gfmt_t f) {
    size_t c = (size_t)(f.ch < 0 ? -f.ch : f.ch); return f.how == H_565 || f.how == H_4444 || f.how == H_5551 ? 2 : f.how == H_2101010 ? 4 : f.how == H_F32 ? c * 4 : c;
}
static void fmt_pack(gfmt_t f, const uint8_t *s, uint8_t *d, size_t n) {   // RGBA8 (or float, for H_F32) texels into what they are put back from
    int c = f.ch < 0 ? -f.ch : f.ch; uint16_t *h = (uint16_t *)d;
    if (f.how == H_F32) { const float *a = (const float *)s; float *b = (float *)d; for (size_t i = 0; i < n; i++) for (int k = 0; k < c; k++) *b++ = a[i * 4 + (size_t)k]; }
    else if (f.how == H_2101010 || f.ch == 4) {
        if (f.how == H_4444) for (size_t i = 0; i < n; i++, s += 4) h[i] = (uint16_t)((s[0] + 8) / 17 << 12 | (s[1] + 8) / 17 << 8 | (s[2] + 8) / 17 << 4 | (s[3] + 8) / 17);
        else if (f.how == H_5551) for (size_t i = 0; i < n; i++, s += 4) h[i] = (uint16_t)((s[0] * 31 + 127) / 255 << 11 | (s[1] * 31 + 127) / 255 << 6 | (s[2] * 31 + 127) / 255 << 1 | s[3] >> 7);
        else memcpy(d, s, n * 4);
    }
    else if (f.how == H_565) for (size_t i = 0; i < n; i++, s += 4) h[i] = (uint16_t)((s[0] * 31 + 127) / 255 << 11 | (s[1] * 63 + 127) / 255 << 5 | (s[2] * 31 + 127) / 255);
    else if (f.ch == -4) for (size_t i = 0; i < n; i++, s += 4, d += 4) { d[0] = s[2]; d[1] = s[1]; d[2] = s[0]; d[3] = s[3]; }
    else if (f.ch == -1) for (size_t i = 0; i < n; i++) d[i] = s[i * 4 + 3];
    else if (f.ch == -2) for (size_t i = 0; i < n; i++) { d[i * 2] = s[i * 4]; d[i * 2 + 1] = s[i * 4 + 3]; }
    else for (size_t i = 0; i < n; i++, s += 4) for (int k = 0; k < c; k++) *d++ = s[k];
}
static int tgt_layers(GLenum t) { return t == GL_TEXTURE_2D_ARRAY || t == GL_TEXTURE_3D || t == GL_TEXTURE_CUBE_MAP_ARRAY; }   // addressed by layer
typedef struct { GLuint fb, draw; int lost, texn; size_t bytes; } grd_t;
static void grd_attach(GLenum tgt, GLuint tex, int lvl, int lay) {
    if (tgt == GL_TEXTURE_CUBE_MAP) gl_(glFramebufferTexture2D)(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_CUBE_MAP_POSITIVE_X + (GLenum)lay, tex, lvl);
    else if (tgt_layers(tgt)) gl_(glFramebufferTextureLayer)(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, tex, lvl, lay);
    else gl_(glFramebufferTexture2D)(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, tgt, tex, lvl);
}
static GLuint tmp_tex(GLenum f, int w, int h) {
    GLuint t; gl_(glGenTextures)(1, &t); GLint was = geti(GL_TEXTURE_BINDING_2D); gl_(glBindTexture)(GL_TEXTURE_2D, t); gl_(glTexStorage2D)(GL_TEXTURE_2D, 1, f, w, h);
    gl_(glTexParameteri)(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST); gl_(glTexParameteri)(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST); gl_(glBindTexture)(GL_TEXTURE_2D, (GLuint)was); return t;
}
static GLuint draw_prog(void) {
    static const char *V = "#version 300 es\nvoid main(){vec2 p=vec2(gl_VertexID==1?3.0:-1.0,gl_VertexID==2?3.0:-1.0);gl_Position=vec4(p,0.0,1.0);}",
        *F = "#version 300 es\nprecision highp float;uniform highp sampler2D t;uniform int l;out vec4 c;void main(){c=texelFetch(t,ivec2(gl_FragCoord.xy),l);}";
    GLuint v = gl_(glCreateShader)(GL_VERTEX_SHADER), f = gl_(glCreateShader)(GL_FRAGMENT_SHADER), p = gl_(glCreateProgram)(); gl_(glShaderSource)(v, 1, &V, NULL); gl_(glShaderSource)(f, 1, &F, NULL);
    gl_(glCompileShader)(v); gl_(glCompileShader)(f); gl_(glAttachShader)(p, v); gl_(glAttachShader)(p, f); gl_(glLinkProgram)(p); gl_(glDeleteShader)(v); gl_(glDeleteShader)(f); return p;
}
// One layer of a level of the bound texture, as it will be put back. 0: it could not be read
static int tex_read(grd_t *g, GLenum tgt, GLuint tex, gfmt_t f, GLenum ifmt, int lvl, int lay, int w, int h, uint8_t *out) {
    uint8_t *tmp = NULL; int ok = 0; GLuint t = 0; gl_clear_err();
    if (f.how == H_BC) {
        int bw, bh, bb = bc_of(ifmt, &bw, &bh), nx = (w + bw - 1) / bw, ny = (h + bh - 1) / bh; size_t nb = (size_t)nx * (size_t)ny; t = tmp_tex(bb == 16 ? GL_RGBA32UI : GL_RGBA16UI, nx, ny);
        gl_(glCopyImageSubData)(tex, tgt, lvl, 0, 0, lay, t, GL_TEXTURE_2D, 0, 0, 0, 0, w, h, 1); ok = !gl_(glGetError)();
        if (ok && (ok = (tmp = malloc(nb * 16)) != NULL)) {
            grd_attach(GL_TEXTURE_2D, t, 0, 0); gl_(glReadPixels)(0, 0, nx, ny, GL_RGBA_INTEGER, GL_UNSIGNED_INT, tmp); ok = !gl_(glGetError)();
            if (bb == 16) memcpy(out, tmp, nb * 16); else { const uint32_t *s = (const uint32_t *)tmp; uint16_t *d = (uint16_t *)out; for (size_t i = 0; i < nb * 4; i++) d[i] = (uint16_t)s[i]; }
        }
    } else {
        GLuint src = tex; GLenum st = tgt; int sl = lvl, sy = lay, fl = f.how == H_F32; size_t n = (size_t)w * (size_t)h; ok = 1;
        if (f.how == H_COPY8) { t = tmp_tex(GL_RGBA8, w, h); gl_(glCopyImageSubData)(tex, tgt, lvl, 0, 0, lay, t, GL_TEXTURE_2D, 0, 0, 0, 0, w, h, 1); ok = !gl_(glGetError)(); src = t; st = GL_TEXTURE_2D; sl = sy = 0; }
        if (f.how == H_DRAW) {
            if (!g->draw) g->draw = draw_prog();
            ok = tgt == GL_TEXTURE_2D && g->draw; t = tmp_tex(GL_RGBA8, w, h); grd_attach(GL_TEXTURE_2D, t, 0, 0); gl_(glUseProgram)(g->draw);
            gl_(glUniform1i)(gl_(glGetUniformLocation)(g->draw, "t"), 0); gl_(glUniform1i)(gl_(glGetUniformLocation)(g->draw, "l"), 0);   // (texelFetch counts from the base level, which is lvl)
            gl_(glViewport)(0, 0, w, h); gl_(glDrawArrays)(GL_TRIANGLES, 0, 3); ok &= !gl_(glGetError)(); src = t; st = GL_TEXTURE_2D; sl = sy = 0;
        }
        if (ok) { grd_attach(st, src, sl, sy); ok = gl_(glCheckFramebufferStatus)(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE; }
        if (ok && (ok = (tmp = malloc(n * (fl ? 16 : 4))) != NULL)) {
            gl_(glReadPixels)(0, 0, w, h, GL_RGBA, fl ? GL_FLOAT : f.how == H_2101010 ? GL_UNSIGNED_INT_2_10_10_10_REV : GL_UNSIGNED_BYTE, tmp); ok = !gl_(glGetError)(); if (ok) fmt_pack(f, tmp, out, n);
        }
    }
    free(tmp); grd_attach(GL_TEXTURE_2D, 0, 0, 0); if (t) gl_(glDeleteTextures)(1, &t);
    gl_clear_err(); return ok;
}
static const GLenum k_tp[] = {GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER, GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T, GL_TEXTURE_WRAP_R, GL_TEXTURE_BASE_LEVEL, GL_TEXTURE_MAX_LEVEL,
    GL_TEXTURE_SWIZZLE_R, GL_TEXTURE_SWIZZLE_G, GL_TEXTURE_SWIZZLE_B, GL_TEXTURE_SWIZZLE_A, GL_TEXTURE_COMPARE_MODE, GL_TEXTURE_COMPARE_FUNC, GL_DEPTH_STENCIL_TEXTURE_MODE};
static const GLenum k_tf[] = {GL_TEXTURE_MIN_LOD, GL_TEXTURE_MAX_LOD, GL_TEXTURE_MAX_ANISOTROPY_EXT};
enum { NTP = 14, NTF = 3 };
enum { T_END, T_TEX, T_LVL, T_SAMP, T_BUF, T_RB, T_FB, T_VAO, T_QRY, T_SH, T_PR };
#define EACH(n, is) for (GLuint n = 1, miss_ = 0; miss_ < 4096; n++, miss_++) if (is(n) && !(miss_ = 0))
static void cap_textures(gbuf_t *b, grd_t *g) {
    EACH(n, gl_(glIsTexture)) {
        int k = 0; gl_clear_err(); for (; k < NTT; k++) { gl_(glBindTexture)(k_ttgt[k], n); if (!gl_(glGetError)()) break; } if (k == NTT) continue;
        GLenum tg = k_ttgt[k], lt = tg == GL_TEXTURE_CUBE_MAP ? GL_TEXTURE_CUBE_MAP_POSITIVE_X : tg; GLint imm = 0, iml = 0, p[NTP] = {0}; GLfloat pf[NTF] = {0}; g->texn++;
        int odd = tg == GL_TEXTURE_BUFFER || tg == 0x8D65, ms = tg == GL_TEXTURE_2D_MULTISAMPLE;
        if (!odd) { gl_(glGetTexParameteriv)(tg, GL_TEXTURE_IMMUTABLE_FORMAT, &imm); gl_(glGetTexParameteriv)(tg, GL_TEXTURE_IMMUTABLE_LEVELS, &iml); }
        if (!odd && !ms) { for (int i = 0; i < NTP; i++) gl_(glGetTexParameteriv)(tg, k_tp[i], &p[i]); for (int i = 0; i < NTF; i++) gl_(glGetTexParameterfv)(tg, k_tf[i], &pf[i]); }
        gb_i(b, T_TEX); gb_i(b, n); gb_i(b, tg); gb_i(b, odd ? -1 : imm); gb_i(b, iml); gb_put(b, p, sizeof p); gb_put(b, pf, sizeof pf); gl_clear_err();
        if (odd) { g->lost++; gl_(glBindTexture)(tg, 0); continue; }
        int plain = 0;
        for (int l = 0; l < (imm ? iml : 16); l++) {
            GLint w = 0, h = 0, d = 0, f = 0, rb = 0, sm = 0; gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_WIDTH, &w); if (!w) continue;
            gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_HEIGHT, &h); gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_DEPTH, &d); gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_INTERNAL_FORMAT, &f);
            gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_RED_SIZE, &rb); gl_(glGetTexLevelParameteriv)(lt, l, GL_TEXTURE_SAMPLES, &sm);
            gfmt_t q = fmt_of((GLenum)f, rb); int lay = tg == GL_TEXTURE_CUBE_MAP ? 6 : tgt_layers(tg) ? (d ? d : 1) : 1, bw, bh, bb = bc_of((GLenum)f, &bw, &bh), read = q.how != H_NONE && !ms;
            size_t one = bb ? (size_t)((w + bw - 1) / bw) * (size_t)((h + bh - 1) / bh) * (size_t)bb : (size_t)w * (size_t)h * fmt_bytes(q);
            if (read && (q.how == H_BC || q.how == H_COPY8 || q.how == H_DRAW)) {   // (a copy and a fetch want a complete texture)
                if (!plain) { plain = 1; gl_(glTexParameteri)(tg, GL_TEXTURE_MIN_FILTER, GL_NEAREST); gl_(glTexParameteri)(tg, GL_TEXTURE_MAG_FILTER, GL_NEAREST); }
                gl_(glTexParameteri)(tg, GL_TEXTURE_BASE_LEVEL, l); gl_(glTexParameteri)(tg, GL_TEXTURE_MAX_LEVEL, l);
            }
            gb_i(b, T_LVL); gb_i(b, l); gb_i(b, w); gb_i(b, h); gb_i(b, d); gb_i(b, f); gb_i(b, rb); gb_i(b, sm); size_t at = b->n; gb_i(b, read ? (int64_t)(one * (size_t)lay) : 0); int ok = read;
            for (int y = 0; y < lay && ok; y++) { uint8_t *o = gb_room(b, one); ok = o && tex_read(g, tg, n, q, (GLenum)f, l, y, w, h, o); gl_(glBindTexture)(tg, n); }
            if (!ok && !b->bad) { b->n = at; gb_i(b, 0); g->lost++; if (read || !q.how) LOG("[gl] save state: texture %u level %d, format %#x %dx%d: what it holds is not kept", n, l, f, w, h); } else g->bytes += one * (size_t)lay;
        }
        if (plain) { gl_(glTexParameteri)(tg, GL_TEXTURE_MIN_FILTER, p[0]); gl_(glTexParameteri)(tg, GL_TEXTURE_MAG_FILTER, p[1]); gl_(glTexParameteri)(tg, GL_TEXTURE_BASE_LEVEL, p[5]); gl_(glTexParameteri)(tg, GL_TEXTURE_MAX_LEVEL, p[6]); }
        gl_(glBindTexture)(tg, 0); gl_clear_err();
    }
}
static void put_texture(gbuf_t *b) {   // after its tag; takes its levels too
    GLuint n = (GLuint)gb_g(b); GLenum tg = (GLenum)gb_g(b); int imm = (int)gb_g(b), iml = (int)gb_g(b); GLint p[NTP]; GLfloat pf[NTF]; gb_get(b, p, sizeof p); gb_get(b, pf, sizeof pf); if (b->bad) return;
    gl_(glBindTexture)(tg, n); if (imm < 0) { gl_(glBindTexture)(tg, 0); gl_clear_err(); return; }
    int first = 1, la = tgt_layers(tg);
    while (!b->bad && b->at + 8 <= b->n) {
        int64_t tag; memcpy(&tag, b->d + b->at, 8); if (tag != T_LVL) break;
        gb_g(b); int l = (int)gb_g(b), w = (int)gb_g(b), h = (int)gb_g(b), d = (int)gb_g(b); GLenum f = (GLenum)gb_g(b); int rb = (int)gb_g(b), sm = (int)gb_g(b); size_t n8 = (size_t)gb_g(b); const uint8_t *s = gb_at(b, n8); if (b->bad) return;
        if (!n8) s = NULL;
        if (!d) d = 1;
        gfmt_t q = fmt_of(f, rb); int bw, bh, bb = bc_of(f, &bw, &bh), cube = tg == GL_TEXTURE_CUBE_MAP; size_t one = bb ? (size_t)((w + bw - 1) / bw) * (size_t)((h + bh - 1) / bh) * (size_t)bb : 0;
        if (tg == GL_TEXTURE_2D_MULTISAMPLE) { gl_(glTexStorage2DMultisample)(tg, sm ? sm : 1, f, w, h, 1); continue; }
        if (imm && first) { if (la) gl_(glTexStorage3D)(tg, iml, f, w, h, d); else gl_(glTexStorage2D)(tg, iml, f, w, h); }
        first = 0;
        if (la) {
            if (imm && s && bb) gl_(glCompressedTexSubImage3D)(tg, l, 0, 0, 0, w, h, d, f, (GLsizei)n8, s);
            else if (imm && s) gl_(glTexSubImage3D)(tg, l, 0, 0, 0, w, h, d, q.uf, q.ut, s);
            else if (!imm && bb) gl_(glCompressedTexImage3D)(tg, l, f, w, h, d, 0, (GLsizei)(one * (size_t)d), s);
            else if (!imm) gl_(glTexImage3D)(tg, l, (GLint)f, w, h, d, 0, q.uf, q.ut, s);
        } else for (int y = 0; y < (cube ? 6 : 1); y++) {
            GLenum ft = cube ? GL_TEXTURE_CUBE_MAP_POSITIVE_X + (GLenum)y : tg; const uint8_t *v = s && cube ? s + n8 / 6 * (size_t)y : s;
            if (imm && s && bb) gl_(glCompressedTexSubImage2D)(ft, l, 0, 0, w, h, f, (GLsizei)one, v);
            else if (imm && s) gl_(glTexSubImage2D)(ft, l, 0, 0, w, h, q.uf, q.ut, v);
            else if (!imm && bb) gl_(glCompressedTexImage2D)(ft, l, f, w, h, 0, (GLsizei)one, v);
            else if (!imm) gl_(glTexImage2D)(ft, l, (GLint)f, w, h, 0, q.uf, q.ut, v);
        }
        GLenum e = gl_(glGetError)(); if (e) LOG("[RED] [gl] save state: texture %u level %d, format %#x %dx%d, was not put back (%#x)", n, l, f, w, h, e);
    }
    if (tg != GL_TEXTURE_2D_MULTISAMPLE) { for (int i = 0; i < NTP; i++) gl_(glTexParameteri)(tg, k_tp[i], p[i]); for (int i = 0; i < NTF; i++) gl_(glTexParameterf)(tg, k_tf[i], pf[i]); }
    gl_(glBindTexture)(tg, 0); gl_clear_err();
}

// ---------- Programs ----------
static int uni_class(GLenum t, int *n) {   // words of a value; → 0 float, 1 int (samplers, images and booleans too), 2 unsigned, 3 matrix
    static const struct { GLenum t; int n, c; } v[] = {{GL_FLOAT, 1, 0}, {GL_FLOAT_VEC2, 2, 0}, {GL_FLOAT_VEC3, 3, 0}, {GL_FLOAT_VEC4, 4, 0}, {GL_INT, 1, 1}, {GL_INT_VEC2, 2, 1}, {GL_INT_VEC3, 3, 1}, {GL_INT_VEC4, 4, 1},
        {GL_BOOL, 1, 1}, {GL_BOOL_VEC2, 2, 1}, {GL_BOOL_VEC3, 3, 1}, {GL_BOOL_VEC4, 4, 1}, {GL_UNSIGNED_INT, 1, 2}, {GL_UNSIGNED_INT_VEC2, 2, 2}, {GL_UNSIGNED_INT_VEC3, 3, 2}, {GL_UNSIGNED_INT_VEC4, 4, 2},
        {GL_FLOAT_MAT2, 4, 3}, {GL_FLOAT_MAT3, 9, 3}, {GL_FLOAT_MAT4, 16, 3}, {GL_FLOAT_MAT2x3, 6, 3}, {GL_FLOAT_MAT2x4, 8, 3}, {GL_FLOAT_MAT3x2, 6, 3}, {GL_FLOAT_MAT3x4, 12, 3}, {GL_FLOAT_MAT4x2, 8, 3}, {GL_FLOAT_MAT4x3, 12, 3}};
    for (size_t i = 0; i < sizeof v / sizeof *v; i++) if (v[i].t == t) { *n = v[i].n; return v[i].c; }
    *n = 1; return 1;
}
static void cap_program(gbuf_t *b, GLuint p) {
    GLint ok = 0, bl = 0, nu = 0, nb = 0; gl_(glGetProgramiv)(p, GL_LINK_STATUS, &ok); gl_(glGetProgramiv)(p, GL_PROGRAM_BINARY_LENGTH, &bl);
    GLuint as[8] = {0}; GLsizei ns = 0; gl_(glGetAttachedShaders)(p, 8, &ns, as); gb_i(b, T_PR); gb_i(b, p); gb_i(b, ok); gb_i(b, ns); gb_put(b, as, sizeof as); if (!ok) return;
    size_t at = b->n; gb_i(b, 0); gb_i(b, 0); void *m = gb_room(b, (size_t)bl); GLsizei gn = 0; GLenum bf = 0;
    if (m) { gl_(glGetProgramBinary)(p, bl, &gn, &bf, m); int64_t v[2] = {gn, bf}; memcpy(b->d + at, v, 16); b->n = at + 16 + (size_t)gn; }
    gl_(glGetProgramiv)(p, GL_ACTIVE_UNIFORM_BLOCKS, &nb); gb_i(b, nb); for (GLint i = 0; i < nb; i++) { GLint v = 0; gl_(glGetActiveUniformBlockiv)(p, (GLuint)i, GL_UNIFORM_BLOCK_BINDING, &v); gb_i(b, v); }
    gl_(glGetProgramiv)(p, GL_ACTIVE_UNIFORMS, &nu);
    for (GLint i = 0; i < nu; i++) {
        char nm[256], e[280]; GLsizei ln = 0; GLint sz = 0, blk = -1; GLenum ty = 0; GLuint ui = (GLuint)i; gl_(glGetActiveUniform)(p, ui, sizeof nm, &ln, &sz, &ty, nm); gl_(glGetActiveUniformsiv)(p, 1, &ui, GL_UNIFORM_BLOCK_INDEX, &blk); if (blk != -1) continue;
        if (ln > 3 && !strcmp(nm + ln - 3, "[0]")) nm[ln - 3] = 0;
        for (GLint k = 0; k < sz; k++) {
            if (k) snprintf(e, sizeof e, "%s[%d]", nm, k); else snprintf(e, sizeof e, "%s", nm);
            GLint l = gl_(glGetUniformLocation)(p, e); if (l < 0) continue;
            int w, c = uni_class(ty, &w); uint32_t v[16] = {0}; if (c == 1) gl_(glGetUniformiv)(p, l, (GLint *)v); else if (c == 2) gl_(glGetUniformuiv)(p, l, v); else gl_(glGetUniformfv)(p, l, (GLfloat *)v);
            gb_i(b, l); gb_i(b, ty); gb_put(b, v, sizeof v);
        }
    }
    gb_i(b, -1); gl_clear_err();
}
static void uni_put(GLuint p, GLint l, GLenum t, const uint32_t *v) {
    int w, c = uni_class(t, &w); const GLfloat *f = (const GLfloat *)v; const GLint *i = (const GLint *)v;
    if (c == 0) { if (w == 1) gl_(glProgramUniform1fv)(p, l, 1, f); else if (w == 2) gl_(glProgramUniform2fv)(p, l, 1, f); else if (w == 3) gl_(glProgramUniform3fv)(p, l, 1, f); else gl_(glProgramUniform4fv)(p, l, 1, f); return; }
    if (c == 1) { if (w == 1) gl_(glProgramUniform1iv)(p, l, 1, i); else if (w == 2) gl_(glProgramUniform2iv)(p, l, 1, i); else if (w == 3) gl_(glProgramUniform3iv)(p, l, 1, i); else gl_(glProgramUniform4iv)(p, l, 1, i); return; }
    if (c == 2) { if (w == 1) gl_(glProgramUniform1uiv)(p, l, 1, v); else if (w == 2) gl_(glProgramUniform2uiv)(p, l, 1, v); else if (w == 3) gl_(glProgramUniform3uiv)(p, l, 1, v); else gl_(glProgramUniform4uiv)(p, l, 1, v); return; }
    switch (t) {
#define M(T, F) case T: gl_(F)(p, l, 1, 0, f); break
        M(GL_FLOAT_MAT2, glProgramUniformMatrix2fv); M(GL_FLOAT_MAT3, glProgramUniformMatrix3fv); M(GL_FLOAT_MAT4, glProgramUniformMatrix4fv); M(GL_FLOAT_MAT2x3, glProgramUniformMatrix2x3fv); M(GL_FLOAT_MAT2x4, glProgramUniformMatrix2x4fv);
        M(GL_FLOAT_MAT3x2, glProgramUniformMatrix3x2fv); M(GL_FLOAT_MAT3x4, glProgramUniformMatrix3x4fv); M(GL_FLOAT_MAT4x2, glProgramUniformMatrix4x2fv); M(GL_FLOAT_MAT4x3, glProgramUniformMatrix4x3fv);
#undef M
    }
}
static int put_program(gbuf_t *b) {   // after its tag; the object is there already (put_objs). 0: it does not link
    GLuint p = (GLuint)gb_g(b); int ok = (int)gb_g(b), ns = (int)gb_g(b); GLuint as[8]; gb_get(b, as, sizeof as); if (b->bad) return 0;
    for (int i = 0; i < ns && i < 8; i++) gl_(glAttachShader)(p, as[i]);
    if (!ok) { gl_clear_err(); return 1; }
    size_t n = (size_t)gb_g(b); GLenum bf = (GLenum)gb_g(b); const void *m = gb_at(b, n); if (b->bad) return 0;
    GLint l = 0; gl_(glProgramBinary)(p, bf, m, (GLsizei)n); gl_(glGetProgramiv)(p, GL_LINK_STATUS, &l); if (!l) { gl_(glLinkProgram)(p); gl_(glGetProgramiv)(p, GL_LINK_STATUS, &l); }
    int nb = (int)gb_g(b); for (int i = 0; i < nb && !b->bad; i++) { GLuint v = (GLuint)gb_g(b); gl_(glUniformBlockBinding)(p, (GLuint)i, v); }
    for (;;) { GLint at = (GLint)gb_g(b); if (at == -1 || b->bad) break; GLenum t = (GLenum)gb_g(b); uint32_t v[16]; gb_get(b, v, sizeof v); if (l) uni_put(p, at, t, v); }
    gl_clear_err(); return l;
}

// ---------- The rest of the objects ----------
static const GLenum k_sp[] = {GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER, GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T, GL_TEXTURE_WRAP_R, GL_TEXTURE_COMPARE_MODE, GL_TEXTURE_COMPARE_FUNC};
static void cap_vao(gbuf_t *b, GLuint n, int natt) {
    static const GLenum q[8] = {GL_VERTEX_ATTRIB_ARRAY_ENABLED, GL_VERTEX_ATTRIB_ARRAY_SIZE, GL_VERTEX_ATTRIB_ARRAY_TYPE, GL_VERTEX_ATTRIB_ARRAY_NORMALIZED, GL_VERTEX_ATTRIB_ARRAY_INTEGER, GL_VERTEX_ATTRIB_ARRAY_STRIDE, GL_VERTEX_ATTRIB_ARRAY_DIVISOR, GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING};
    gl_(glBindVertexArray)(n); gb_i(b, T_VAO); gb_i(b, n); gb_i(b, geti(GL_ELEMENT_ARRAY_BUFFER_BINDING)); gb_i(b, natt);
    for (int i = 0; i < natt; i++) {
        GLint v[8] = {0}; void *p = NULL; for (int k = 0; k < 8; k++) gl_(glGetVertexAttribiv)((GLuint)i, q[k], &v[k]);
        gl_(glGetVertexAttribPointerv)((GLuint)i, GL_VERTEX_ATTRIB_ARRAY_POINTER, &p); gb_put(b, v, sizeof v); gb_i(b, (int64_t)(uintptr_t)p);
    }
}
static void put_vao(gbuf_t *b) {
    GLuint n = (GLuint)gb_g(b), eb = (GLuint)gb_g(b); int na = (int)gb_g(b); gl_(glBindVertexArray)(n); gl_(glBindBuffer)(GL_ELEMENT_ARRAY_BUFFER, eb);
    for (int i = 0; i < na && !b->bad; i++) {
        GLint v[8]; gb_get(b, v, sizeof v); const void *p = (const void *)(uintptr_t)gb_g(b); GLuint a = (GLuint)i; gl_(glBindBuffer)(GL_ARRAY_BUFFER, (GLuint)v[7]);
        if (v[7] || !n) { if (v[4]) gl_(glVertexAttribIPointer)(a, v[1], (GLenum)v[2], v[5], p); else gl_(glVertexAttribPointer)(a, v[1], (GLenum)v[2], (GLboolean)v[3], v[5], p); }
        gl_(glVertexAttribDivisor)(a, (GLuint)v[6]); if (v[0]) gl_(glEnableVertexAttribArray)(a); else gl_(glDisableVertexAttribArray)(a);
    }
    gl_(glBindBuffer)(GL_ARRAY_BUFFER, 0); gl_clear_err();
}
static GLenum att_of(int i, int nc) { return i < nc ? GL_COLOR_ATTACHMENT0 + (GLenum)i : i == nc ? GL_DEPTH_ATTACHMENT : GL_STENCIL_ATTACHMENT; }
static void cap_fb(gbuf_t *b, GLuint n, int nc, int nd) {
    gl_(glBindFramebuffer)(GL_FRAMEBUFFER, n); gb_i(b, T_FB); gb_i(b, n); gb_i(b, geti(GL_READ_BUFFER)); gb_i(b, nd); for (int i = 0; i < nd; i++) gb_i(b, geti(GL_DRAW_BUFFER0 + (GLenum)i));
    gb_i(b, nc + 2);
    for (int i = 0; i < nc + 2; i++) {
        GLenum a = att_of(i, nc); GLint v[5] = {0}; gl_(glGetFramebufferAttachmentParameteriv)(GL_FRAMEBUFFER, a, GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE, &v[0]);
        if (v[0]) gl_(glGetFramebufferAttachmentParameteriv)(GL_FRAMEBUFFER, a, GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME, &v[1]);
        if (v[0] == GL_TEXTURE) {
            gl_(glGetFramebufferAttachmentParameteriv)(GL_FRAMEBUFFER, a, GL_FRAMEBUFFER_ATTACHMENT_TEXTURE_LEVEL, &v[2]); gl_(glGetFramebufferAttachmentParameteriv)(GL_FRAMEBUFFER, a, GL_FRAMEBUFFER_ATTACHMENT_TEXTURE_CUBE_MAP_FACE, &v[3]);
            gl_(glGetFramebufferAttachmentParameteriv)(GL_FRAMEBUFFER, a, GL_FRAMEBUFFER_ATTACHMENT_TEXTURE_LAYER, &v[4]);
        }
        gb_put(b, v, sizeof v);
    }
    gl_clear_err();
}
static void put_fb(gbuf_t *b) {
    GLuint n = (GLuint)gb_g(b); GLenum rd = (GLenum)gb_g(b), dr[16] = {0}; int nd = (int)gb_g(b); for (int i = 0; i < nd && !b->bad; i++) { GLenum d = (GLenum)gb_g(b); if (i < 16) dr[i] = d; }
    int na = (int)gb_g(b); gl_(glBindFramebuffer)(GL_FRAMEBUFFER, n);
    for (int i = 0; i < na && !b->bad; i++) {
        GLint v[5]; gb_get(b, v, sizeof v); GLenum a = att_of(i, na - 2); GLuint o = (GLuint)v[1];
        if (v[0] == GL_RENDERBUFFER) gl_(glFramebufferRenderbuffer)(GL_FRAMEBUFFER, a, GL_RENDERBUFFER, o);
        else if (v[0] == GL_TEXTURE && v[3]) gl_(glFramebufferTexture2D)(GL_FRAMEBUFFER, a, (GLenum)v[3], o, v[2]);
        else if (v[0] == GL_TEXTURE) {   // the kind it is of decides which call takes it
            gl_(glFramebufferTexture2D)(GL_FRAMEBUFFER, a, GL_TEXTURE_2D, o, v[2]); if (!gl_(glGetError)()) continue;
            gl_(glFramebufferTextureLayer)(GL_FRAMEBUFFER, a, o, v[2], v[4]); if (gl_(glGetError)()) gl_(glFramebufferTexture2D)(GL_FRAMEBUFFER, a, GL_TEXTURE_2D_MULTISAMPLE, o, v[2]);
        }
    }
    gl_(glDrawBuffers)(nd > 16 ? 16 : nd, dr); gl_(glReadBuffer)(rd); gl_clear_err();
}
// Names that must be generated: the ones of the list (ascending) are made, whatever comes between them in the driver's order goes again. → 1: all of them
static int put_names(const GLuint *v, int n, void (*gen)(GLsizei, GLuint *), void (*del)(GLsizei, const GLuint *)) {
    if (!n) return 1;
    GLuint top = v[n - 1], *x = malloc(sizeof *x * (top + 8)); int nx = 0, got = 0; if (!x) return 0;
    for (GLuint k = 0; k < top + 8 && got < n; k++) { GLuint g = 0; gen(1, &g); int w = 0; for (int i = 0; i < n; i++) w |= v[i] == g; if (w) got++; else x[nx++] = g; }
    if (nx) del(nx, x);
    free(x); return got == n;
}
typedef struct { GLuint n; GLenum kind; } gobj_t;   // kind: a shader's type, 0 a program
static int put_objs(const gobj_t *v, int n) {
    if (!n) return 1;
    GLuint top = 0; for (int i = 0; i < n; i++) if (v[i].n > top) top = v[i].n;
    GLuint *x = malloc(sizeof *x * (top + 8)); int nx = 0, got = 0; if (!x) return 0;
    for (GLuint want = 1; want <= top; want++) {
        const gobj_t *o = NULL; for (int i = 0; i < n; i++) if (v[i].n == want) o = &v[i];
        GLuint g = o && !o->kind ? gl_(glCreateProgram)() : gl_(glCreateShader)(o ? o->kind : GL_VERTEX_SHADER);
        if (g == want && o) got++; else { if (g != want) LOG("[RED] [gl] save state: the driver gave name %u for %u", g, want); x[nx++] = g; }
    }
    for (int i = 0; i < nx; i++) if (gl_(glIsProgram)(x[i])) gl_(glDeleteProgram)(x[i]); else gl_(glDeleteShader)(x[i]);
    free(x); return got == n;
}
static void gl_wipe(void) {   // every object the context has goes
    gl_(glUseProgram)(0); gl_(glBindVertexArray)(0); gl_(glBindFramebuffer)(GL_FRAMEBUFFER, 0); gl_(glBindRenderbuffer)(GL_RENDERBUFFER, 0); ctx_plain(); gl_(glBindBuffer)(GL_ELEMENT_ARRAY_BUFFER, 0);
    EACH(n, gl_(glIsFramebuffer)) gl_(glDeleteFramebuffers)(1, &n);
    EACH(n, gl_(glIsVertexArray)) gl_(glDeleteVertexArrays)(1, &n);
    EACH(n, gl_(glIsSampler)) gl_(glDeleteSamplers)(1, &n);
    EACH(n, gl_(glIsQuery)) gl_(glDeleteQueries)(1, &n);
    EACH(n, gl_(glIsTexture)) gl_(glDeleteTextures)(1, &n);
    EACH(n, gl_(glIsRenderbuffer)) gl_(glDeleteRenderbuffers)(1, &n);
    EACH(n, gl_(glIsBuffer)) gl_(glDeleteBuffers)(1, &n);
    EACH(n, gl_(glIsProgram)) gl_(glDeleteProgram)(n);
    EACH(n, gl_(glIsShader)) gl_(glDeleteShader)(n);
    for (int i = 0; i < GH_SYNC; i++) if (g_gh_sync[i]) { gl_(glDeleteSync)((GLsync)g_gh_sync[i]); g_gh_sync[i] = NULL; }   // (a sync of before a load counts as reached: gs_lost)
    gl_(glFinish)(); gl_clear_err();
}

// ---------- A state ----------
struct ss_gl { int has, ctx, win; uint64_t thread; struct { EGLint id; int used; } cfg[GH_CFG]; gctx_t c; size_t n; uint8_t *d; ss_blob z; };
typedef struct { gbuf_t b; gctx_t *c; char *why; size_t nwhy; int ok; } gjob_t;
static void gl_capture(void *a) {
    gjob_t *j = a; gbuf_t *b = &j->b; FP_IN; long long t0 = mono_ns(); grd_t g = {0}; int nb = 0, mapped = 0, np = 0, nf = 0;
    if (geti(GL_MAJOR_VERSION) * 10 + geti(GL_MINOR_VERSION) < 32) { snprintf(j->why, j->nwhy, "the phone's OpenGL is too old for it"); goto out; }
    gl_(glFinish)(); gctx_t *c = j->c; ctx_get(c); ctx_plain(); int nc = geti(GL_MAX_COLOR_ATTACHMENTS), nd = geti(GL_MAX_DRAW_BUFFERS);
    EACH(n, gl_(glIsBuffer)) {
        GLint64 sz = 0; GLint us = 0, mp = 0; gl_(glBindBuffer)(GL_COPY_READ_BUFFER, n); gl_(glGetBufferParameteri64v)(GL_COPY_READ_BUFFER, GL_BUFFER_SIZE, &sz); gl_(glGetBufferParameteriv)(GL_COPY_READ_BUFFER, GL_BUFFER_USAGE, &us);
        gl_(glGetBufferParameteriv)(GL_COPY_READ_BUFFER, GL_BUFFER_MAPPED, &mp); mapped += mp != 0; nb++; gb_i(b, T_BUF); gb_i(b, n); gb_i(b, sz); gb_i(b, us); if (!sz) continue;
        const void *m = mp ? NULL : gl_(glMapBufferRange)(GL_COPY_READ_BUFFER, 0, (GLsizeiptr)sz, GL_MAP_READ_BIT); void *q = gb_room(b, (size_t)sz);
        if (q && m) memcpy(q, m, (size_t)sz); else if (q) memset(q, 0, (size_t)sz);
        if (m) gl_(glUnmapBuffer)(GL_COPY_READ_BUFFER);
        g.bytes += (size_t)sz;
    }
    gl_(glBindBuffer)(GL_COPY_READ_BUFFER, 0);
    if (mapped) { snprintf(j->why, j->nwhy, "the game is writing a graphics buffer: try again"); goto back; }
    EACH(n, gl_(glIsRenderbuffer)) {
        static const GLenum q[4] = {GL_RENDERBUFFER_INTERNAL_FORMAT, GL_RENDERBUFFER_WIDTH, GL_RENDERBUFFER_HEIGHT, GL_RENDERBUFFER_SAMPLES}; GLint v[4] = {0}; gl_(glBindRenderbuffer)(GL_RENDERBUFFER, n);
        for (int i = 0; i < 4; i++) gl_(glGetRenderbufferParameteriv)(GL_RENDERBUFFER, q[i], &v[i]);
        gb_i(b, T_RB); gb_i(b, n); gb_put(b, v, sizeof v);
    }
    EACH(n, gl_(glIsSampler)) {
        GLint v[7]; GLfloat f[NTF] = {0}; for (int i = 0; i < 7; i++) gl_(glGetSamplerParameteriv)(n, k_sp[i], &v[i]); for (int i = 0; i < NTF; i++) gl_(glGetSamplerParameterfv)(n, k_tf[i], &f[i]);
        gb_i(b, T_SAMP); gb_i(b, n); gb_put(b, v, sizeof v); gb_put(b, f, sizeof f);
    }
    EACH(n, gl_(glIsQuery)) { gb_i(b, T_QRY); gb_i(b, n); }
    EACH(n, gl_(glIsVertexArray)) cap_vao(b, n, c->natt);
    cap_vao(b, 0, c->natt);
    EACH(n, gl_(glIsFramebuffer)) { cap_fb(b, n, nc, nd); nf++; }
    EACH(n, gl_(glIsShader)) {
        GLint ty = 0, ok = 0, del = 0, ln = 0; gl_(glGetShaderiv)(n, GL_SHADER_TYPE, &ty); gl_(glGetShaderiv)(n, GL_COMPILE_STATUS, &ok); gl_(glGetShaderiv)(n, GL_DELETE_STATUS, &del); gl_(glGetShaderiv)(n, GL_SHADER_SOURCE_LENGTH, &ln);
        gb_i(b, T_SH); gb_i(b, n); gb_i(b, ty); gb_i(b, ok); gb_i(b, del); gb_i(b, ln); char *s = gb_room(b, (size_t)ln); if (s && ln) gl_(glGetShaderSource)(n, ln, NULL, s);
    }
    EACH(n, gl_(glIsProgram)) { cap_program(b, n); np++; }
    gl_(glBindVertexArray)(0); gl_(glGenFramebuffers)(1, &g.fb); gl_(glBindFramebuffer)(GL_FRAMEBUFFER, g.fb); cap_textures(b, &g); gb_i(b, T_END);
    gl_(glBindFramebuffer)(GL_FRAMEBUFFER, 0); gl_(glDeleteFramebuffers)(1, &g.fb); if (g.draw) { gl_(glUseProgram)(0); gl_(glDeleteProgram)(g.draw); }
    j->ok = !b->bad; if (b->bad) snprintf(j->why, j->nwhy, "there is not enough memory");
    LOG("[gl] save state: %d textures (%d parts not kept), %d buffers, %d programs, %d framebuffers, %zu MB, %d ms", g.texn, g.lost, nb, np, nf, g.bytes >> 20, (int)((mono_ns() - t0) / 1000000));
back:
    ctx_set(c); gl_(glFinish)();
out:
    FP_OUT;
}
static void gl_restore(void *a) {
    gjob_t *j = a; gbuf_t *b = &j->b; FP_IN; long long t0 = mono_ns(); int nt = 0, np = 0, bad = 0; gl_(glFinish)(); gl_wipe();
    enum { NO = 65536 }; GLuint *va = malloc(NO * 4), *sa = malloc(NO * 4), *qu = malloc(NO * 4); gobj_t *ob = malloc(NO * sizeof *ob); int nva = 0, nsa = 0, nqu = 0, nob = 0; if (!va || !sa || !qu || !ob) die("save state: no memory");
    // Three times through the list: which names have to be there; the objects; and the ones that name others (framebuffers, vertex arrays)
    for (int pass = 0; pass < 3; pass++) {
        b->at = 0;
        if (pass == 1) {
            if (!put_names(va, nva, gl_(glGenVertexArrays), gl_(glDeleteVertexArrays)) || !put_names(sa, nsa, gl_(glGenSamplers), gl_(glDeleteSamplers)) || !put_names(qu, nqu, gl_(glGenQueries), gl_(glDeleteQueries)) || !put_objs(ob, nob)) die("save state: the driver did not give the game's OpenGL names again");
            ctx_plain();
        }
        for (int go = 1; go && !b->bad; ) switch ((int)gb_g(b)) {
            case T_END: go = 0; break;
            case T_BUF: {
                GLuint n = (GLuint)gb_g(b); size_t sz = (size_t)gb_g(b); GLenum us = (GLenum)gb_g(b); const void *d = gb_at(b, sz); if (pass != 1 || b->bad) break;
                gl_(glBindBuffer)(GL_COPY_WRITE_BUFFER, n); if (sz) gl_(glBufferData)(GL_COPY_WRITE_BUFFER, (GLsizeiptr)sz, d, us);
                gl_(glBindBuffer)(GL_COPY_WRITE_BUFFER, 0); break;
            }
            case T_RB: {
                GLuint n = (GLuint)gb_g(b); GLint v[4]; gb_get(b, v, sizeof v); if (pass != 1) break;
                gl_(glBindRenderbuffer)(GL_RENDERBUFFER, n); if (!v[1] || !v[2]) break;
                if (v[3]) gl_(glRenderbufferStorageMultisample)(GL_RENDERBUFFER, v[3], (GLenum)v[0], v[1], v[2]); else gl_(glRenderbufferStorage)(GL_RENDERBUFFER, (GLenum)v[0], v[1], v[2]);
                break;
            }
            case T_SAMP: {
                GLuint n = (GLuint)gb_g(b); GLint v[7]; GLfloat f[NTF]; gb_get(b, v, sizeof v); gb_get(b, f, sizeof f); if (!pass && nsa < NO) sa[nsa++] = n;
                if (pass == 1) { for (int i = 0; i < 7; i++) gl_(glSamplerParameteri)(n, k_sp[i], v[i]); for (int i = 0; i < NTF; i++) gl_(glSamplerParameterf)(n, k_tf[i], f[i]); }
                break;
            }
            case T_QRY: { GLuint n = (GLuint)gb_g(b); if (!pass && nqu < NO) qu[nqu++] = n; break; }
            case T_VAO: {
                if (pass == 2) { put_vao(b); break; }
                GLuint n = (GLuint)gb_g(b); gb_g(b); size_t na = (size_t)gb_g(b); gb_at(b, na * 40); if (!pass && n && nva < NO) va[nva++] = n;
                break;
            }
            case T_FB: { if (pass == 2) { put_fb(b); break; } gb_g(b); gb_g(b); size_t nd = (size_t)gb_g(b); gb_at(b, nd * 8); size_t na = (size_t)gb_g(b); gb_at(b, na * 20); break; }
            case T_SH: {
                GLuint n = (GLuint)gb_g(b); GLenum ty = (GLenum)gb_g(b); int ok = (int)gb_g(b), del = (int)gb_g(b), ln = (int)gb_g(b); const char *s = gb_at(b, (size_t)ln); if (!pass && nob < NO) ob[nob++] = (gobj_t){n, ty};
                if (pass == 1 && ln && !b->bad) { GLint l = ln - 1; gl_(glShaderSource)(n, 1, &s, &l); if (ok) gl_(glCompileShader)(n); }
                if (pass == 2 && del) gl_(glDeleteShader)(n);
                break;
            }
            case T_PR: {
                if (pass == 1) { bad += !put_program(b); np++; break; }
                GLuint n = (GLuint)gb_g(b); int ok = (int)gb_g(b); gb_g(b); gb_at(b, 32); if (!pass && nob < NO) ob[nob++] = (gobj_t){n, 0};
                if (!ok) break;
                size_t bn = (size_t)gb_g(b); gb_g(b); gb_at(b, bn); size_t k = (size_t)gb_g(b); gb_at(b, k * 8); while (!b->bad && (GLint)gb_g(b) != -1) gb_at(b, 72);
                break;
            }
            case T_TEX: if (pass == 1) { put_texture(b); nt++; } else gb_at(b, 32 + NTP * 4 + NTF * 4); break;
            case T_LVL: { gb_at(b, 56); size_t k = (size_t)gb_g(b); gb_at(b, k); break; }
            default: b->bad = 1;
        }
    }
    free(va); free(sa); free(qu); free(ob);
    if (b->bad) die("save state: the game's OpenGL objects could not be read back");
    ctx_set(j->c); gl_(glFinish)(); j->ok = 1;
    LOG("[gl] save state: %d textures and %d programs put back, %d programs did not link, %d ms", nt, np, bad, (int)((mono_ns() - t0) / 1000000));
    FP_OUT;
}
int dm_ss_call(uint64_t thread, void (*fn)(void *), void *arg);   // hle_thread.c
uint64_t dm_nvn_frame_count(void);
int vka_gl_only(void) { return g_gh_cur >= 0 && g_surf_game && !dm_nvn_frame_count(); }   // a game whose frames are OpenGL's
int vka_gl_frames(void) { return g_gl_frames; }
void vka_gl_ss_free(struct ss_gl *o) { if (!o) return; free(o->d); dm_ss_pack_free(&o->z); free(o); }
struct ss_gl *vka_gl_ss_save(char *why, size_t n) {   // the game standing. NULL: why
    struct ss_gl *o = calloc(1, sizeof *o); if (!o) { snprintf(why, n, "there is not enough memory"); return NULL; }
    if (!vka_gl_only()) return o;
    if (g_nsh || g_gh_ctxs != 1) { LOG("[gl] save state: %d contexts, %d shared images: not covered", g_gh_ctxs, g_nsh); snprintf(why, n, "this game's use of OpenGL is not covered"); free(o); return NULL; }
    o->has = 1; o->ctx = g_gh_cur; o->thread = g_gh_ctx[g_gh_cur].thread; o->win = -1;
    for (int i = 0; i < GH_SURF; i++) if (g_gh_surf[i].real && g_gh_surf[i].real == g_surf_game) o->win = i;
    for (int i = 0; i < GH_CFG; i++) { o->cfg[i].used = g_gh_cfg[i].real != NULL; o->cfg[i].id = g_gh_cfg[i].id; }
    gjob_t j = {.c = &o->c, .why = why, .nwhy = n}; if (!dm_ss_call(o->thread, gl_capture, &j)) snprintf(why, n, "the game's OpenGL thread did not answer");
    if (!j.ok) { free(j.b.d); free(o); return NULL; }
    o->d = j.b.d; o->n = j.b.n; return o;
}
void vka_gl_ss_pack(struct ss_gl *o) { if (o->d && !o->z.b) { dm_ss_pack(o->d, o->n, &o->z); free(o->d); o->d = NULL; } }   // (the game may run again)
void vka_gl_ss_io(ss_ar *a, struct ss_gl **pp) {
    struct ss_gl *o = *pp; if (a->rd) { o = *pp = calloc(1, sizeof *o); if (!o) { a->bad = 1; return; } }
    ss_io(a, o, sizeof *o); if (a->rd) { o->d = NULL; memset(&o->z, 0, sizeof o->z); if (a->bad) { memset(o, 0, sizeof *o); return; } }
    if (o->has) dm_ss_pack_io(a, &o->z);
}
int vka_gl_ss_fit(const struct ss_gl *o, char *why, size_t n) {
    if (!o->has != !vka_gl_only()) { snprintf(why, n, "%s", o->has ? "the game is still starting" : "the game has begun to draw with OpenGL since"); return 0; }
    if (o->has && (g_nsh || g_gh_ctxs != 1)) { snprintf(why, n, "this game's use of OpenGL is not covered"); return 0; }
    if (o->has && g_gh_ctx[g_gh_cur].thread != o->thread) { snprintf(why, n, "the game draws on another thread now"); return 0; }
    return 1;
}
void vka_gl_ss_load(struct ss_gl *o) {   // the game standing, its memory put back
    if (!o->has) return;
    gjob_t j = {.c = &o->c}; j.b.n = o->z.n; if (!(j.b.d = malloc(o->z.n + 1)) || !dm_ss_unpack(&o->z, j.b.d)) die("save state: the game's OpenGL objects could not be unpacked");
    // The handles the state's game holds stand for this run's
    gh_t c = g_gh_ctx[g_gh_cur]; memset(g_gh_ctx, 0, sizeof g_gh_ctx); g_gh_cur = o->ctx; g_gh_ctx[g_gh_cur] = c; memset(g_gh_surf, 0, sizeof g_gh_surf); if (o->win >= 0) g_gh_surf[o->win].real = g_surf_game;
    for (int i = 0; i < GH_CFG; i++) if (o->cfg[i].used && (!g_gh_cfg[i].real || g_gh_cfg[i].id != o->cfg[i].id)) {
        const EGLint q[] = {EGL_CONFIG_ID, o->cfg[i].id, EGL_NONE}; EGLConfig k = NULL; EGLint m = 0; gl_(eglChooseConfig)(g_dpy, q, &k, 1, &m); g_gh_cfg[i] = (gh_t){.real = m ? k : NULL, .id = o->cfg[i].id};
    }
    if (!dm_ss_call(c.thread, gl_restore, &j)) die("save state: the game's OpenGL thread did not answer");
    free(j.b.d);
}
static void gl_ss_after(int foreign) { if (foreign) for (int i = 0; i < g_nfwd; i++) vka_gl_fwd[i] = sym(g_fwd_name[i]); }   // the functions behind the stubs the game's memory names
DM_SS_AFTER(gl_ss_after) DM_SS_KEEP(g_fwd_name) DM_SS_KEEP(g_nfwd) DM_SS_KEEP(g_gh_syncu) DM_SS_KEEP(g_gl_str) DM_SS_KEEP(g_gl_strn)
