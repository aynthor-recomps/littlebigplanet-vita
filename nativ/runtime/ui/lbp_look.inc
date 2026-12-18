/* lbp_look.inc (included by lbp_menu.inc): how LittleBigPlanet's menu looks on a computer -- the game's own craft
 * world, drawn here and nothing loaded: felt and cardboard, running stitches, buttons and stars on threads. The pieces:
 * the scene behind (craft_load.h's stage, without its progress), felt panels and stitched edges, the tabs' icons, and
 * the welcome guide's pictures: keys, a mouse, a controller and a Vita, each showing what to press. */
namespace look {
using craftload::col; using craftload::ease; using craftload::spring; using craftload::clamp01; using craftload::noise;
enum : unsigned {
	CREAM = 0xF3E6CF, PAPER = 0xF7EFDF, PAPER_D = 0xE4D5B8, INK = 0x4A3320, THREAD = 0xA07C52,
	ORANGE = 0xE8553A, ORANGE_D = 0xB83E27, YELLOW = 0xFFC857, YELLOW_D = 0xD98E2B, TEAL = 0x3F95A6, TEAL_D = 0x256876,
	GREEN = 0x8CC152, GREEN_D = 0x5E8A4A, FELT = 0x203038, FELT_D = 0x172329, FELT_L = 0x2E4450, FELT_H = 0x3A5664 };
inline ImVec4 v4(unsigned rgb, float a = 1) { return ImVec4((rgb >> 16 & 255) / 255.0f, (rgb >> 8 & 255) / 255.0f, (rgb & 255) / 255.0f, a); }
inline ImVec2 add(ImVec2 a, ImVec2 b) { return ImVec2(a.x + b.x, a.y + b.y); }

/* a dashed line along a polyline (a running stitch): on, off in px */
inline void dash_poly(ImDrawList *dl, const ImVec2 *p, int n, bool closed, float on, float off, float th, ImU32 c) {
	float used = 0; bool down = true;
	for (int i = 0; i < (closed ? n : n - 1); i++) {
		const ImVec2 a = p[i], b = p[(i + 1) % n]; const float L = sqrtf((b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y));
		if (L <= 0) continue;
		float d = 0;
		while (d < L) {
			const float want = (down ? on : off) - used, e = fminf(L, d + want);
			if (down) dl->AddLine(ImVec2(a.x + (b.x - a.x) * d / L, a.y + (b.y - a.y) * d / L), ImVec2(a.x + (b.x - a.x) * e / L, a.y + (b.y - a.y) * e / L), c, th);
			used += e - d; d = e;
			if (used >= (down ? on : off) - 0.001f) { used = 0; down = !down; }
		}
	}
}
inline void stitched_rect(ImDrawList *dl, ImVec2 a, ImVec2 b, float rounding, float inset, float on, float th, ImU32 c) {
	dl->PathRect(ImVec2(a.x + inset, a.y + inset), ImVec2(b.x - inset, b.y - inset), fmaxf(0, rounding - inset));
	ImVector<ImVec2> pts; pts.swap(dl->_Path); dl->PathClear();
	dash_poly(dl, pts.Data, pts.Size, true, on, on * 0.7f, th, c);
}
/* a piece of felt: its shadow, the sheet (lighter at the top), its nap, and the stitch round its edge */
inline void felt(ImDrawList *dl, ImVec2 a, ImVec2 b, float r, unsigned fill, unsigned edge, float em, float alpha = 1, bool stitch = true, unsigned thread = CREAM) {
	dl->AddRectFilled(ImVec2(a.x + em * 0.12f, a.y + em * 0.22f), ImVec2(b.x + em * 0.12f, b.y + em * 0.3f), IM_COL32(0, 0, 0, (int)(70 * alpha)), r);
	dl->AddRectFilled(a, b, col(edge, alpha), r);
	dl->AddRectFilled(a, ImVec2(b.x, b.y - em * 0.12f), col(fill, alpha), r);
	const int nap = (int)fminf(220, (b.x - a.x) * (b.y - a.y) / (em * em * 1.2f));
	for (int k = 0; k < nap; k++) {   /* fibres, fixed in place (a hash of their number) */
		const float x = a.x + r * 0.5f + noise(k * 7 + 1) * (b.x - a.x - r), y = a.y + r * 0.5f + noise(k * 7 + 2) * (b.y - a.y - r), an = noise(k * 7 + 3) * 6.283f, l = em * (0.18f + 0.25f * noise(k * 7 + 4));
		dl->AddLine(ImVec2(x, y), ImVec2(x + cosf(an) * l, y + sinf(an) * l * 0.6f), k & 1 ? IM_COL32(255, 255, 255, (int)(14 * alpha)) : IM_COL32(0, 0, 0, (int)(26 * alpha)), fmaxf(1, em * 0.06f));
	}
	if (stitch) stitched_rect(dl, a, b, r, em * 0.42f, em * 0.55f, fmaxf(1.5f, em * 0.11f), col(thread, 0.75f * alpha));
}
/* paper (the welcome guide's card): cream, a thread stitched round it, a strip of tape at the top */
inline void paper(ImDrawList *dl, ImVec2 a, ImVec2 b, float em, float alpha = 1) {
	dl->AddRectFilled(ImVec2(a.x + em * 0.3f, a.y + em * 0.5f), ImVec2(b.x + em * 0.3f, b.y + em * 0.6f), IM_COL32(0, 0, 0, (int)(70 * alpha)), em * 0.6f);
	dl->AddRectFilled(a, b, col(PAPER_D, alpha), em * 0.6f);
	dl->AddRectFilled(a, ImVec2(b.x, b.y - em * 0.15f), col(PAPER, alpha), em * 0.6f);
	for (int k = 0; k < 160; k++) {   /* its grain */
		const float x = a.x + em + noise(k * 5 + 11) * (b.x - a.x - 2 * em), y = a.y + em + noise(k * 5 + 12) * (b.y - a.y - 2 * em);
		dl->AddCircleFilled(ImVec2(x, y), em * (0.04f + 0.06f * noise(k * 5 + 13)), IM_COL32(120, 90, 50, (int)(22 * alpha)), 6);
	}
	stitched_rect(dl, a, b, em * 0.6f, em * 0.55f, em * 0.6f, fmaxf(1.5f, em * 0.12f), col(THREAD, 0.8f * alpha));
	const float cx = (a.x + b.x) * 0.5f;
	dl->AddRectFilled(ImVec2(cx - em * 3.2f, a.y - em * 0.55f), ImVec2(cx + em * 3.2f, a.y + em * 0.6f), IM_COL32(255, 236, 170, (int)(185 * alpha)));
}
/* everything drawn since `v0` turned by `an` about `c` (ImGui draws only upright: this is how a thing tilts) */
inline void turn_from(ImDrawList *dl, int v0, float an, ImVec2 c) {
	const float s = sinf(an), k = cosf(an);
	for (int i = v0; i < dl->VtxBuffer.Size; i++) { ImVec2 &p = dl->VtxBuffer[i].pos; const float x = p.x - c.x, y = p.y - c.y; p = ImVec2(c.x + x * k - y * s, c.y + x * s + y * k); }
}
inline void text_c(ImDrawList *dl, ImFont *f, float size, ImVec2 c, ImU32 col_, const char *t) {
	const ImVec2 z = f->CalcTextSizeA(size, FLT_MAX, 0, t); dl->AddText(f, size, ImVec2(c.x - z.x * 0.5f, c.y - z.y * 0.5f), col_, t);
}

/* ---- the tabs' icons, `r` the half-size, in one colour */
enum { IC_GEAR, IC_PICTURE, IC_PAD, IC_GLOBE, IC_ONLINE, IC_STAR, IC_HELP, IC_KEYS };
inline void icon(ImDrawList *dl, int id, ImVec2 c, float r, ImU32 k) {
	const float th = fmaxf(1.5f, r * 0.16f);
	switch (id) {
	case IC_GEAR:
		for (int i = 0; i < 8; i++) { const float an = i * 0.7854f; const ImVec2 d(cosf(an), sinf(an)), n(-d.y, d.x); const float w = r * 0.2f;
			ImVec2 q[4] = {add(c, ImVec2(d.x * r * 0.6f - n.x * w, d.y * r * 0.6f - n.y * w)), add(c, ImVec2(d.x * r - n.x * w, d.y * r - n.y * w)), add(c, ImVec2(d.x * r + n.x * w, d.y * r + n.y * w)), add(c, ImVec2(d.x * r * 0.6f + n.x * w, d.y * r * 0.6f + n.y * w))};
			dl->AddConvexPolyFilled(q, 4, k); }
		dl->AddCircle(c, r * 0.58f, k, 24, th * 1.6f); dl->AddCircleFilled(c, r * 0.16f, k);
		break;
	case IC_PICTURE:
		dl->AddRect(ImVec2(c.x - r, c.y - r * 0.75f), ImVec2(c.x + r, c.y + r * 0.75f), k, r * 0.18f, 0, th);
		dl->AddTriangleFilled(ImVec2(c.x - r * 0.75f, c.y + r * 0.55f), ImVec2(c.x - r * 0.2f, c.y - r * 0.2f), ImVec2(c.x + r * 0.3f, c.y + r * 0.55f), k);
		dl->AddTriangleFilled(ImVec2(c.x + r * 0.05f, c.y + r * 0.55f), ImVec2(c.x + r * 0.4f, c.y + r * 0.1f), ImVec2(c.x + r * 0.78f, c.y + r * 0.55f), k);
		dl->AddCircleFilled(ImVec2(c.x + r * 0.45f, c.y - r * 0.35f), r * 0.16f, k);
		break;
	case IC_PAD:
		dl->AddCircleFilled(ImVec2(c.x - r * 0.62f, c.y + r * 0.1f), r * 0.4f, k); dl->AddCircleFilled(ImVec2(c.x + r * 0.62f, c.y + r * 0.1f), r * 0.4f, k);
		dl->AddRectFilled(ImVec2(c.x - r * 0.7f, c.y - r * 0.45f), ImVec2(c.x + r * 0.7f, c.y + r * 0.3f), k, r * 0.3f);
		dl->AddCircleFilled(ImVec2(c.x - r * 1.0f, c.y + r * 0.35f), r * 0.28f, k); dl->AddCircleFilled(ImVec2(c.x + r * 1.0f, c.y + r * 0.35f), r * 0.28f, k);
		{ const ImU32 h = IM_COL32(0, 0, 0, 150);
		  dl->AddLine(ImVec2(c.x - r * 0.75f, c.y - r * 0.05f), ImVec2(c.x - r * 0.35f, c.y - r * 0.05f), h, th); dl->AddLine(ImVec2(c.x - r * 0.55f, c.y - r * 0.25f), ImVec2(c.x - r * 0.55f, c.y + r * 0.15f), h, th);
		  dl->AddCircleFilled(ImVec2(c.x + r * 0.45f, c.y - r * 0.12f), r * 0.1f, h); dl->AddCircleFilled(ImVec2(c.x + r * 0.68f, c.y + r * 0.05f), r * 0.1f, h); }
		break;
	case IC_GLOBE:
		dl->AddCircle(c, r * 0.92f, k, 32, th); dl->AddEllipse(c, ImVec2(r * 0.4f, r * 0.92f), k, 0, 28, th);
		dl->AddLine(ImVec2(c.x - r * 0.92f, c.y), ImVec2(c.x + r * 0.92f, c.y), k, th);
		dl->AddLine(ImVec2(c.x - r * 0.75f, c.y - r * 0.5f), ImVec2(c.x + r * 0.75f, c.y - r * 0.5f), k, th * 0.8f); dl->AddLine(ImVec2(c.x - r * 0.75f, c.y + r * 0.5f), ImVec2(c.x + r * 0.75f, c.y + r * 0.5f), k, th * 0.8f);
		break;
	case IC_ONLINE:
		for (int i = 0; i < 3; i++) { dl->PathArcTo(ImVec2(c.x, c.y + r * 0.6f), r * (0.45f + 0.4f * i), -2.36f, -0.785f, 16); dl->PathStroke(k, 0, th * 1.3f); }
		dl->AddCircleFilled(ImVec2(c.x, c.y + r * 0.6f), r * 0.17f, k);
		break;
	case IC_STAR: { ImVec2 p[10]; for (int i = 0; i < 10; i++) { const float an = -1.5708f + i * 0.62832f, q = i & 1 ? 0.45f : 1; p[i] = ImVec2(c.x + cosf(an) * r * q, c.y + sinf(an) * r * q + r * 0.08f); } dl->AddConcavePolyFilled(p, 10, k); break; }
	case IC_HELP:
		dl->AddCircle(c, r * 0.92f, k, 32, th);
		dl->PathArcTo(ImVec2(c.x, c.y - r * 0.2f), r * 0.3f, 3.4f, 6.9f, 14); dl->PathLineTo(ImVec2(c.x, c.y + r * 0.22f)); dl->PathStroke(k, 0, th * 1.2f);
		dl->AddCircleFilled(ImVec2(c.x, c.y + r * 0.5f), th * 0.9f, k);
		break;
	case IC_KEYS:
		for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) dl->AddRectFilled(ImVec2(c.x - r + i * r * 0.7f, c.y - r * 0.55f + j * r * 0.6f), ImVec2(c.x - r + i * r * 0.7f + r * 0.55f, c.y - r * 0.55f + j * r * 0.6f + r * 0.45f), k, r * 0.1f);
		dl->AddRectFilled(ImVec2(c.x - r * 0.6f, c.y + r * 0.62f), ImVec2(c.x + r * 0.6f, c.y + r * 0.9f), k, r * 0.1f);
		break;
	}
}

/* ---- the welcome guide's pictures. A key: its cap, `on` lit orange and pressed down */
inline void key(ImDrawList *dl, ImFont *f, ImVec2 a, float w, float h, const char *label, float on) {
	const float d = h * 0.14f * on;
	dl->AddRectFilled(ImVec2(a.x, a.y + h * 0.16f), ImVec2(a.x + w, a.y + h + h * 0.04f), IM_COL32(0, 0, 0, 50), h * 0.2f);
	dl->AddRectFilled(ImVec2(a.x, a.y + d), ImVec2(a.x + w, a.y + h), col(on > 0.5f ? ORANGE_D : 0xC9B894), h * 0.2f);
	dl->AddRectFilled(ImVec2(a.x, a.y + d), ImVec2(a.x + w, a.y + h - h * 0.14f), col(on > 0.5f ? ORANGE : 0xFFFBF2), h * 0.2f);
	text_c(dl, f, h * 0.42f, ImVec2(a.x + w * 0.5f, a.y + d + (h - h * 0.14f) * 0.5f), on > 0.5f ? IM_COL32(255, 255, 255, 255) : col(INK), label);
}
/* a mouse, upright, `h` tall: either button lit (front: orange, rear: teal) */
inline void mouse(ImDrawList *dl, ImVec2 c, float h, float left, float right) {
	const float w = h * 0.62f, r = w * 0.5f; const ImVec2 a(c.x - w * 0.5f, c.y - h * 0.5f), b(c.x + w * 0.5f, c.y + h * 0.5f);
	dl->AddRectFilled(ImVec2(a.x + h * 0.04f, a.y + h * 0.06f), ImVec2(b.x + h * 0.04f, b.y + h * 0.06f), IM_COL32(0, 0, 0, 50), r);
	dl->AddRectFilled(a, b, col(0xFFFBF2), r);
	const float split = a.y + h * 0.42f;
	dl->AddRectFilled(a, ImVec2(c.x, split), left > 0 ? col(ORANGE, 0.35f + 0.65f * left) : col(0xFFFBF2), r, ImDrawFlags_RoundCornersTopLeft);
	dl->AddRectFilled(ImVec2(c.x, a.y), ImVec2(b.x, split), right > 0 ? col(TEAL, 0.35f + 0.65f * right) : col(0xFFFBF2), r, ImDrawFlags_RoundCornersTopRight);
	dl->AddRect(a, b, col(INK, 0.8f), r, 0, h * 0.035f);
	dl->AddLine(ImVec2(a.x, split), ImVec2(b.x, split), col(INK, 0.6f), h * 0.025f); dl->AddLine(ImVec2(c.x, a.y), ImVec2(c.x, split), col(INK, 0.6f), h * 0.025f);
	dl->AddRectFilled(ImVec2(c.x - w * 0.07f, a.y + h * 0.13f), ImVec2(c.x + w * 0.07f, a.y + h * 0.27f), col(INK, 0.7f), w * 0.07f);
}
/* a controller, `w` wide, seen from above: its sticks pushed (lx, ly, rx, ry in -1..1), the lit inputs (bits below)
 * glowing, the triggers drawn above it */
enum { P_A = 1, P_B = 2, P_X = 4, P_Y = 8, P_LT = 16, P_RT = 32, P_LB = 64, P_RB = 128, P_GUIDE = 256, P_LS = 512 };
inline void pad(ImDrawList *dl, ImFont *f, ImVec2 c, float w, float lx, float ly, float rx, float ry, int lit) {
	const float s = w / 100.0f; auto P = [&](float x, float y) { return ImVec2(c.x + x * s, c.y + y * s); };
	const ImU32 body = col(0xFFFBF2), line = col(INK, 0.85f), glow = col(ORANGE), soft = col(0xE4D5B8);
	auto trig = [&](float x, bool on, const char *t) {   /* LT / RT: a tab behind the shoulder, its name on it */
		dl->AddRectFilled(P(x - 10, -31), P(x + 10, -14), line, 5 * s); dl->AddRectFilled(P(x - 8.6f, -29.6f), P(x + 8.6f, -14), on ? glow : soft, 4 * s);
		text_c(dl, f, 7.5f * s, P(x, -23.5f), on ? IM_COL32(255, 255, 255, 255) : col(INK), t);
	};
	trig(-27, lit & P_LT, "LT"); trig(27, lit & P_RT, "RT");
	for (int k = 0; k < 2; k++) { const bool on = lit & (k ? P_RB : P_LB); const float x0 = k ? 12 : -38, x1 = k ? 38 : -12;
		dl->AddRectFilled(P(x0, -17), P(x1, -10), line, 3.5f * s); dl->AddRectFilled(P(x0 + 1.3f, -15.7f), P(x1 - 1.3f, -10), on ? glow : soft, 3 * s); }
	/* the body: a bar and two grips -- drawn three times: the shadow, a little larger in the line's colour (the outline
	 * of the whole), then the body */
	for (int pass = 0; pass < 3; pass++) {
		const ImU32 k = pass == 0 ? IM_COL32(0, 0, 0, 45) : pass == 1 ? line : body; const float o = pass == 0 ? 3 : 0, g = pass == 1 ? 1.6f : 0;
		dl->AddRectFilled(P(-40 - g + o, -13 - g + o), P(40 + g + o, 9 + g + o), k, (12 + g) * s);
		dl->AddCircleFilled(P(-29 + o, 10 + o), (14 + g) * s, k, 36); dl->AddCircleFilled(P(29 + o, 10 + o), (14 + g) * s, k, 36);
	}
	{	const ImU32 k = col(INK, 0.75f);   /* the d-pad, lower left */
		dl->AddRectFilled(P(-17, 1), P(-12, 15), k, 1.5f * s); dl->AddRectFilled(P(-21.5f, 5.5f), P(-7.5f, 10.5f), k, 1.5f * s); }
	auto stick = [&](float x, float y, float dx, float dy, bool on) {
		dl->AddCircleFilled(P(x, y), 8.5f * s, line, 28); dl->AddCircleFilled(P(x, y), 7.2f * s, soft, 28);
		dl->AddCircleFilled(P(x + dx * 3.5f, y + dy * 3.5f), 5.4f * s, on ? glow : col(INK, 0.85f), 24);
		dl->AddCircle(P(x + dx * 3.5f, y + dy * 3.5f), 3.2f * s, IM_COL32(255, 255, 255, 60), 20, 1.0f * s);
	};
	stick(-27, -1, lx, ly, lit & P_LS); stick(12, 8, rx, ry, false);
	struct { float x, y; int bit; unsigned k; const char *t; } fb[4] = {{27, 4, P_A, GREEN, "A"}, {33.5f, -2.5f, P_B, ORANGE, "B"}, {20.5f, -2.5f, P_X, TEAL, "X"}, {27, -9, P_Y, YELLOW, "Y"}};
	for (auto &b : fb) {
		const bool on = lit & b.bit;
		if (on) dl->AddCircleFilled(P(b.x, b.y), 6.8f * s, col(b.k, 0.35f), 20);
		dl->AddCircleFilled(P(b.x, b.y), 4.3f * s, line, 20); dl->AddCircleFilled(P(b.x, b.y), 3.3f * s, on ? col(b.k) : soft, 20);
		text_c(dl, f, 5.2f * s, P(b.x, b.y), on ? IM_COL32(255, 255, 255, 255) : col(INK), b.t);
	}
	dl->AddCircleFilled(P(0, -5), 4.4f * s, line, 20); dl->AddCircleFilled(P(0, -5), 3.3f * s, lit & P_GUIDE ? glow : soft, 20);
	if (lit & P_GUIDE) dl->AddCircle(P(0, -5), 7.5f * s, col(ORANGE, 0.55f), 20, 1.6f * s);
	dl->AddCircleFilled(P(-7, -5), 1.6f * s, col(INK, 0.6f)); dl->AddCircleFilled(P(7, -5), 1.6f * s, col(INK, 0.6f));   /* (View, Menu) */
}
/* the arrow of a pointer, its tip at p */
inline void pointer(ImDrawList *dl, ImVec2 p, float h) {
	ImVec2 q[7] = {p, ImVec2(p.x, p.y + h), ImVec2(p.x + h * 0.26f, p.y + h * 0.76f), ImVec2(p.x + h * 0.44f, p.y + h * 1.08f), ImVec2(p.x + h * 0.56f, p.y + h * 1.02f), ImVec2(p.x + h * 0.4f, p.y + h * 0.7f), ImVec2(p.x + h * 0.72f, p.y + h * 0.7f)};
	dl->AddConcavePolyFilled(q, 7, IM_COL32(255, 255, 255, 255)); dl->AddPolyline(q, 7, col(INK), ImDrawFlags_Closed, fmaxf(1.2f, h * 0.06f));
}
/* the scene behind the menu: the craft stage, risen by `a` (0..1) */
inline void scene(ImDrawList *dl, float w, float h, float t, float a) { craftload::draw(dl, nullptr, w, h, t, a, 0, false); }
}   /* namespace look */
