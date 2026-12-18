/* The handheld's loading picture (overlay.cpp, while gfx_gpu_hold_tick holds the game): a little handmade stage -- a
 * card sun with turning rays, cotton clouds, stars hung on threads, felt and cardboard hills sliding by, a sewing button
 * rolling over them -- with the progress sewn across the front, the needle at its head. All drawn here, nothing loaded.
 * It rises over the game's last picture and drops away from the next one: `a` is how far up it is, 0 to 1. */
#pragma once
namespace craftload {
inline float clamp01(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
inline float ease(float x) { x = clamp01(x); return x * x * (3 - 2 * x); }
inline float spring(float x) { x = clamp01(x); const float c = 1.15f, y = x - 1; return 1 + (c + 1) * y * y * y + c * y * y; }   /* (past its place a little, and back) */
inline float part(float a, float from, float to) { return (a - from) / (to - from); }
inline ImU32 col(unsigned rgb, float a = 1) { return IM_COL32(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int)(255 * clamp01(a))); }
inline float noise(int i) { unsigned x = (unsigned)i * 2654435761u; x ^= x >> 15; x *= 2246822519u; x ^= x >> 13; return (x & 0xffff) / 65535.0f; }

struct Hills { float base, amp, len, speed; unsigned felt, dark, light; float from; };   /* (a layer: in the 1080-high stage's units; from: when it begins to rise) */
inline float hill_y(const Hills &h, float x, float t) {
	const float u = (x + t * h.speed) / h.len;
	return h.base - h.amp * (0.62f * sinf(u) + 0.28f * sinf(u * 2.17f + 1.3f) + 0.1f * sinf(u * 4.3f + 0.4f));
}
inline void dashes(ImDrawList *dl, float s, const Hills &h, float W, float t, float lift, float below, float on, float off, float th, ImU32 c) {   /* a running stitch following the hill */
	const float pitch = on + off, x0 = -fmodf(t * h.speed, pitch);
	for (float x = x0 - pitch; x < W; x += pitch) {
		const ImVec2 a(x * s, (hill_y(h, x, t) + below + lift) * s), b((x + on) * s, (hill_y(h, x + on, t) + below + lift) * s);
		dl->AddLine(ImVec2(a.x, a.y + 2 * s), ImVec2(b.x, b.y + 2 * s), IM_COL32(0, 0, 0, 60), th * s);
		dl->AddLine(a, b, c, th * s);
	}
}
inline void slab(ImDrawList *dl, ImVec2 a, ImVec2 b, ImVec2 c, ImVec2 d, ImU32 c0, ImU32 c1) {   /* a quad, c0 along a-b to c1 along c-d */
	dl->PrimReserve(6, 4); const ImVec2 uv = ImGui::GetFontTexUvWhitePixel(); const unsigned v = dl->_VtxCurrentIdx;
	dl->PrimWriteIdx((ImDrawIdx)v); dl->PrimWriteIdx((ImDrawIdx)(v + 1)); dl->PrimWriteIdx((ImDrawIdx)(v + 2)); dl->PrimWriteIdx((ImDrawIdx)v); dl->PrimWriteIdx((ImDrawIdx)(v + 2)); dl->PrimWriteIdx((ImDrawIdx)(v + 3));
	dl->PrimWriteVtx(a, uv, c0); dl->PrimWriteVtx(b, uv, c0); dl->PrimWriteVtx(c, uv, c1); dl->PrimWriteVtx(d, uv, c1);
}
inline void hills(ImDrawList *dl, float s, const Hills &h, float W, float t, float lift) {
	const float step = 20; ImVec2 edge[160]; int n = 0;
	for (float x = 0; x < W + step && n < 160; x += step) edge[n++] = ImVec2(x * s, (hill_y(h, x, t) + lift) * s);
	for (int i = 0; i + 1 < n; i++) {   /* a soft shadow behind, then the sheet: lighter at its edge */
		const ImVec2 a = edge[i], b = edge[i + 1]; const float bot = 1300 * s, sh = 34 * s;
		slab(dl, ImVec2(a.x, a.y - sh), ImVec2(b.x, b.y - sh), b, a, IM_COL32(0, 0, 0, 0), IM_COL32(0, 0, 0, 46));
		slab(dl, a, b, ImVec2(b.x, bot), ImVec2(a.x, bot), col(h.felt), col(h.dark));
	}
	for (int k = 0; k < 110; k++) {   /* the felt's nap: short fibres that travel with it */
		const float span = W + 200, wx = fmodf(noise(k * 5 + 1) * span + 40000 - fmodf(t * h.speed, span), span) - 100, d = 26 + noise(k * 5 + 2) * 300, l = 8 + noise(k * 5 + 3) * 12, an = noise(k * 5 + 4) * 6.28f;
		const float y = hill_y(h, wx, t) + lift + d;
		if (y > 1090) continue;
		dl->AddLine(ImVec2(wx * s, y * s), ImVec2((wx + cosf(an) * l) * s, (y + sinf(an) * l * 0.6f) * s), col(k % 3 ? h.light : h.dark, 0.55f), 2 * s);
	}
	dl->AddPolyline(edge, n, col(h.light), 0, 7 * s);
}
inline void cloud(ImDrawList *dl, float x, float y, float k, float s, float a) {   /* cotton wool */
	static const float p[7][3] = {{-118, 12, 46}, {-64, -22, 62}, {0, -44, 76}, {70, -20, 64}, {122, 14, 44}, {40, 18, 56}, {-36, 20, 58}};
	for (int pass = 0; pass < 3; pass++) for (int i = 0; i < 7; i++) {
		const float r = p[i][2] * k * (pass == 2 ? 0.72f : 1);
		const ImVec2 c((x + p[i][0] * k - (pass == 2 ? 8 * k : 0)) * s, (y + p[i][1] * k + (pass == 0 ? 13 * k : pass == 2 ? -10 * k : 0)) * s);
		dl->AddCircleFilled(c, r * s, pass == 0 ? IM_COL32(20, 60, 78, (int)(60 * a)) : pass == 1 ? col(0xE9E3D6, a) : col(0xFBF8F0, a), 28);
	}
}
inline void star(ImDrawList *dl, ImVec2 c, float r, float turn, ImU32 fill, ImU32 thread, float s) {   /* a felt star and its stitches */
	ImVec2 p[10], q[10];
	for (int pass = 0; pass < 2; pass++) {
		for (int i = 0; i < 10; i++) { const float an = turn - 1.5708f + i * 0.62832f, k = i & 1 ? 0.5f : 1; p[i] = ImVec2(c.x + cosf(an) * r * k + (pass ? 0 : 4 * s), c.y + sinf(an) * r * k + (pass ? 0 : 7 * s)); q[i] = ImVec2(c.x + cosf(an) * r * k * 0.76f, c.y + sinf(an) * r * k * 0.76f); }
		dl->AddConcavePolyFilled(p, 10, pass ? fill : IM_COL32(0, 0, 0, 50));
	}
	for (int i = 0; i < 10; i++) { const ImVec2 a = q[i], b = q[(i + 1) % 10]; for (int k = 0; k < 2; k++) { const float f = k * 0.5f + 0.08f, g = f + 0.28f; dl->AddLine(ImVec2(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f), ImVec2(a.x + (b.x - a.x) * g, a.y + (b.y - a.y) * g), thread, 3 * s); } }
}
inline void button(ImDrawList *dl, ImVec2 c, float r, float turn, unsigned body, unsigned rim, float s) {   /* a sewing button, four holes and a cross of thread */
	dl->AddCircleFilled(ImVec2(c.x + 5 * s, c.y + 9 * s), r, IM_COL32(0, 0, 0, 60), 40);
	dl->AddCircleFilled(c, r, col(rim), 40); dl->AddCircleFilled(ImVec2(c.x, c.y - r * 0.04f), r * 0.93f, col(body), 40);
	dl->AddCircle(c, r * 0.7f, col(rim), 36, r * 0.07f);
	dl->PathArcTo(c, r * 0.83f, 3.6f, 4.9f, 12); dl->PathStroke(IM_COL32(255, 255, 255, 110), 0, r * 0.06f);
	ImVec2 h[4]; for (int i = 0; i < 4; i++) { const float an = turn + 0.7854f + i * 1.5708f; h[i] = ImVec2(c.x + cosf(an) * r * 0.3f, c.y + sinf(an) * r * 0.3f); dl->AddCircleFilled(h[i], r * 0.11f, col(0x4A2418), 16); }
	dl->AddLine(h[0], h[2], col(0xF3E6CF), r * 0.1f); dl->AddLine(h[1], h[3], col(0xF3E6CF), r * 0.1f);
}
inline void words(ImDrawList *dl, ImFont *f, float size, float cx, float y, const char *t, ImU32 c, ImU32 under, float s) {
	const ImVec2 z = f->CalcTextSizeA(size, FLT_MAX, 0, t); const float x = cx - z.x * 0.5f, b = size * 0.018f;
	dl->AddText(f, size, ImVec2(x, y + 4 * s), under, t);
	dl->AddText(f, size, ImVec2(x - b, y), c, t); dl->AddText(f, size, ImVec2(x + b, y), c, t); dl->AddText(f, size, ImVec2(x, y - b), c, t);   /* (a hand's pen is thin: gone over) */
}
inline void draw(ImDrawList *dl, ImFont *hand, float w, float h, float t, float a, float done, bool strip = true) {   /* (strip false: no progress -- the computer's menu behind) */
	if (a <= 0) return;
	const float s = h / 1080, W = w / s;   /* the stage is 1080 high */
	const float sky = ease(part(a, 0, 0.5f));
	dl->AddRectFilledMultiColor(ImVec2(0, 0), ImVec2(w, h * 0.8f), col(0x2B8AA3, sky), col(0x2B8AA3, sky), col(0xF6D9A0, sky), col(0xF6D9A0, sky));
	dl->AddRectFilled(ImVec2(0, h * 0.8f), ImVec2(w, h), col(0xF6D9A0, sky));
	{	/* the sun, on a stick that brings it up */
		const float up = spring(part(a, 0.15f, 0.8f)); const ImVec2 c(W * 0.5f * s, (1150 - 700 * up) * s);
		for (int i = 0; i < 16; i++) {
			const float an = t * 0.18f + i * 0.3927f, r0 = 190 * s, r1 = (i & 1 ? 1500 : 1300) * s;
			dl->AddTriangleFilled(ImVec2(c.x + cosf(an) * r0 * 0.4f, c.y + sinf(an) * r0 * 0.4f), ImVec2(c.x + cosf(an - 0.1f) * r1, c.y + sinf(an - 0.1f) * r1), ImVec2(c.x + cosf(an + 0.1f) * r1, c.y + sinf(an + 0.1f) * r1), col(0xFFF1C4, 0.16f * sky));
		}
		const float r = (196 + 4 * sinf(t * 1.6f)) * s;
		dl->AddCircleFilled(ImVec2(c.x + 6 * s, c.y + 12 * s), r, IM_COL32(60, 30, 0, (int)(50 * sky)), 64);
		dl->AddCircleFilled(c, r, col(0xF29B38, sky), 64); dl->AddCircleFilled(c, r * 0.9f, col(0xFFC857, sky), 64);
		for (int i = 0; i < 36; i++) { const float an = -t * 0.1f + i * 0.17453f; dl->PathArcTo(c, r * 0.78f, an, an + 0.1f, 4); dl->PathStroke(col(0xFFF3D6, sky), 0, 5 * s); }
	}
	for (int i = 0; i < 4; i++) {   /* the clouds */
		const float span = W + 700, x = fmodf(noise(i + 40) * span + i * span * 0.25f + t * (14 + 9 * i), span) - 350, up = ease(part(a, 0.1f + 0.06f * i, 0.7f + 0.06f * i));
		cloud(dl, x, 150 + 95 * ((i * 2) % 4) + 8 * sinf(t * 0.7f + i) - 520 * (1 - up), 0.7f + 0.17f * i, s, sky);
	}
	for (int i = 0; i < 7; i++) {   /* stars on threads, each with its own swing */
		static const unsigned cs[4] = {0xE8553A, 0xFFE08A, 0x8CC152, 0xF3E6CF};
		const float drop = spring(part(a, 0.2f + 0.05f * i, 0.75f + 0.04f * i)), len = (110 + 210 * noise(i * 3 + 9)) * drop, sw = 0.13f * sinf(t * (1.1f + 0.2f * noise(i)) + i * 1.7f);
		const float x = W * (0.07f + 0.143f * i); const ImVec2 top(x * s, -8 * s), c((x + sinf(sw) * len) * s, (cosf(sw) * len - 60 * (1 - drop)) * s); const float r = (40 + 16 * noise(i * 3 + 5)) * s;
		dl->AddLine(top, ImVec2(c.x, c.y - r * 0.7f), col(0xF3E6CF, sky), 3 * s);
		if (i == 2 || i == 5) button(dl, c, r * 0.85f, sw * 3, i == 2 ? 0x4FA3B8 : 0xE8553A, i == 2 ? 0x2F7D8C : 0xB83E27, s);
		else star(dl, c, r, sw * 2, col(cs[i % 4], sky), col(i % 4 == 1 || i % 4 == 3 ? 0xB8863A : 0xF3E6CF, sky), s);
	}
	static const Hills layer[3] = {
		{700, 90, 330, 26, 0x8FB86A, 0x5E8A4A, 0xA9CC82, 0.1f},
		{800, 74, 270, 62, 0x3F95A6, 0x256876, 0x62B4C2, 0.2f},
		{905, 46, 360, 120, 0xC9A77A, 0x9C7848, 0xE0C398, 0.3f}};
	for (int i = 0; i < 3; i++) {
		const float lift = 620 * (1 - spring(part(a, layer[i].from, layer[i].from + 0.65f)));
		if (i == 2) {   /* the button, rolling over the middle hill, hopping now and then */
			const Hills &m = layer[1]; const float r = 62, bx = W * 0.5f + 70 * sinf(t * 0.5f), hop = fmaxf(0, sinf(t * 1.9f)) * fmaxf(0, sinf(t * 0.63f)) * 120;
			const float y = hill_y(m, bx, t) - r + 620 * (1 - spring(part(a, 0.35f, 1))) - hop;
			button(dl, ImVec2(bx * s, y * s), r * s, t * m.speed / r * 1.6f, 0xE8553A, 0xB83E27, s);
		}
		hills(dl, s, layer[i], W, t, lift);
		dashes(dl, s, layer[i], W, t, lift, 22, 30, 20, 5, col(0xF3E6CF, 0.9f));
	}
	if (strip) {	/* the strip of felt the progress is sewn on, pinned by its two buttons */
		const float lift = 420 * (1 - spring(part(a, 0.4f, 1))), x0 = W * 0.5f - 520, x1 = W * 0.5f + 520, y = 1000 + lift;
		dl->AddRectFilled(ImVec2((x0 - 54) * s, (y - 34) * s), ImVec2((x1 + 60) * s, (y + 46) * s), IM_COL32(0, 0, 0, 60), 40 * s);
		dl->AddRectFilled(ImVec2((x0 - 60) * s, (y - 42) * s), ImVec2((x1 + 60) * s, (y + 38) * s), col(0xB83E27), 40 * s);
		dl->AddRectFilled(ImVec2((x0 - 60) * s, (y - 44) * s), ImVec2((x1 + 60) * s, (y + 32) * s), col(0xE8553A), 38 * s);
		const float head = x0 + (x1 - x0) * clamp01(done), pitch = 40;
		for (float x = x0; x < x1 - 4; x += pitch) {
			const float e = fminf(x + 26, x1);
			dl->AddLine(ImVec2(x * s, (y - 6) * s), ImVec2(e * s, (y - 6) * s), col(0x9C3420, 0.75f), 5 * s);   /* the holes to come */
			if (head > x) { const float g = fminf(e, head); dl->AddLine(ImVec2(x * s, (y - 3) * s), ImVec2(g * s, (y - 3) * s), IM_COL32(0, 0, 0, 70), 12 * s); dl->AddLine(ImVec2(x * s, (y - 6) * s), ImVec2(g * s, (y - 6) * s), col(0xFFF3D6), 11 * s); }
		}
		button(dl, ImVec2((x0 - 60) * s, (y - 6) * s), 40 * s, 0.3f, 0xFFC857, 0xD98E2B, s); button(dl, ImVec2((x1 + 60) * s, (y - 6) * s), 40 * s, 0.9f, 0xFFC857, 0xD98E2B, s);
		const float dip = sinf(t * 5), nx = head + 6, ny = y - 6 - 12 * dip;   /* the needle, in and out, its thread looping behind */
		const ImVec2 tip(nx * s, ny * s), eye((nx + 92) * s, (ny - 66) * s);
		dl->AddBezierCubic(ImVec2(head * s, (y - 6) * s), ImVec2((nx + 40) * s, (ny + 10 - 70 * fabsf(dip)) * s), ImVec2((nx + 150) * s, (ny - 150) * s), eye, col(0xFFF3D6), 5 * s);
		dl->AddTriangleFilled(ImVec2(tip.x + 3 * s, tip.y + 8 * s), ImVec2(eye.x + 1 * s, eye.y + 16 * s), ImVec2(eye.x + 13 * s, eye.y + 8 * s), IM_COL32(0, 0, 0, 60));
		dl->AddTriangleFilled(tip, ImVec2(eye.x - 6 * s, eye.y - 8 * s), ImVec2(eye.x + 7 * s, eye.y + 8 * s), col(0xDCE3E8)); dl->AddCircleFilled(eye, 10 * s, col(0xDCE3E8), 18); dl->AddCircleFilled(eye, 4 * s, col(0x6B7780), 12);
	}
	if (hand) {   /* what is being made, a new line every few seconds, on a crooked paper tag */
		const float every = 3.4f, u = fmodf(t, every); const char *line = thorlang::tr((int)(t / every) % thorlang::SAYS);
		const float show = ease(u / 0.35f) * ease((every - u) / 0.35f), fs = 62 * s, pop = spring(part(a, 0.45f, 1)), cy = (440 - 900 * (1 - pop)) * s, cx = w * 0.5f, bob = 6 * sinf(t * 1.3f) * s;
		const float hw = 470 * s, hh = 74 * s, k = 0.02f * sinf(t * 0.9f);
		ImVec2 p[4] = {{-hw, -hh}, {hw, -hh}, {hw, hh}, {-hw, hh}}, q[4];
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < 4; i++) q[i] = ImVec2(cx + p[i].x - p[i].y * k + (pass ? 0 : 8 * s), cy + bob + p[i].y + p[i].x * k + (pass ? 0 : 14 * s));
			dl->AddConvexPolyFilled(q, 4, pass ? col(0xF3E6CF) : IM_COL32(0, 0, 0, 60));
		}
		for (int e = 0; e < 4; e++) { const ImVec2 A = q[e], B = q[(e + 1) & 3]; const float L = sqrtf((B.x - A.x) * (B.x - A.x) + (B.y - A.y) * (B.y - A.y)), dx = (B.x - A.x) / L, dy = (B.y - A.y) / L;
			for (float d = 18 * s; d < L - 18 * s; d += 30 * s) { const float g = fminf(d + 18 * s, L - 16 * s); dl->AddLine(ImVec2(A.x + dx * d - dy * 13 * s, A.y + dy * d + dx * 13 * s), ImVec2(A.x + dx * g - dy * 13 * s, A.y + dy * g + dx * 13 * s), col(0xA07C52), 3.5f * s); } }
		dl->AddRectFilled(ImVec2(cx - 70 * s, cy + bob - hh - 20 * s), ImVec2(cx + 70 * s, cy + bob - hh + 18 * s), IM_COL32(255, 236, 170, 190));   /* tape */
		words(dl, hand, fs, cx, cy + bob - fs * 0.56f, line, col(0x4A3320, show), IM_COL32(0, 0, 0, 0), s);
	}
}
}
