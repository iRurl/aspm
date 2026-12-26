import { ref } from 'vue';
import { fetchAiStatus } from '../api/ai.js';

// 全局共享的 AI 功能开关状态；默认关闭，接口成功后再更新
const aiEnabled = ref(false);
let loadingPromise = null;

/**
 * 拉取 AI 功能开关状态并更新共享 ref。
 * 并发调用会复用同一个进行中的 Promise；失败时置为 false 且不抛错。
 * @returns {Promise<void>}
 */
export function loadAiFeature() {
  if (loadingPromise) return loadingPromise;
  loadingPromise = (async () => {
    try {
      const status = await fetchAiStatus();
      // http.js 已直接返回响应体 JSON，因此 status 本身就是 { enabled, ... }
      aiEnabled.value = !!(status && status.enabled);
    } catch {
      aiEnabled.value = false;
    } finally {
      loadingPromise = null;
    }
  })();
  return loadingPromise;
}

/**
 * AI 功能开关 composable：调用时立即触发一次状态加载（不阻塞返回）。
 * @returns {{ aiEnabled: import('vue').Ref<boolean>, loadAiFeature: () => Promise<void> }}
 */
export function useAiFeature() {
  loadAiFeature();
  return { aiEnabled, loadAiFeature };
}

export { aiEnabled };
