/* SPIRV-Tools' optimizer over a translated shader (Android; runtime/platform/android/build-spirv-opt.sh makes the library).
 * The translator keeps the USSE's registers as word arrays, so a module loads, masks and shifts its way through every lane:
 * LittleBigPlanet's fragment shaders come to 1 MB. Desktop drivers see through that; the Adreno's compiler took 2-7 s each on
 * an AYN Thor, and minutes on some, the game stopped meanwhile. Optimized, they are 50-370 KB (2026-12-10). */
#include "spirv-tools/optimizer.hpp"
#include <cstdint>
#include <cstdlib>
#include <cstring>
extern "C" __attribute__((visibility("default"))) int spv_optimize(uint32_t **words, uint32_t *nwords) {   /* in place (malloc'd); 0: left as it was */
	spvtools::Optimizer o(SPV_ENV_VULKAN_1_0);
	o.SetMessageConsumer([](spv_message_level_t, const char *, const spv_position_t &, const char *) {});
	o.RegisterPerformancePasses();
	std::vector<uint32_t> out;
	spvtools::OptimizerOptions opt; opt.set_run_validator(false);
	if (!o.Run(*words, *nwords, &out, opt) || out.empty()) return 0;
	uint32_t *w = (uint32_t *)malloc(out.size() * 4); if (!w) return 0;
	memcpy(w, out.data(), out.size() * 4);
	free(*words); *words = w; *nwords = (uint32_t)out.size();
	return 1;
}
