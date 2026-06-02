// Monaco Editor 配置
// 使用 CDN 方式加载，避免 worker 配置问题

let monacoInstance = null

export async function loadMonaco() {
  if (monacoInstance) {
    return monacoInstance
  }

  try {
    // 动态导入 Monaco Editor
    const monaco = await import('monaco-editor')
    
    // 配置环境
    if (typeof window !== 'undefined') {
      window.MonacoEnvironment = {
        getWorkerUrl: function (moduleId, label) {
          // 使用 CDN 加载 worker
          return `https://cdn.jsdelivr.net/npm/monaco-editor@0.44.0/min/vs/base/worker/workerMain.js`
        }
      }
    }

    monacoInstance = monaco
    return monaco
  } catch (error) {
    throw error
  }
}

export { monacoInstance as monaco }
