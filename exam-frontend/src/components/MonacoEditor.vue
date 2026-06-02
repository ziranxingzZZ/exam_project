<template>
  <div ref="container" class="monaco-editor-wrapper"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { loadMonaco } from '../utils/monaco'

const props = defineProps({
  modelValue: { type: String, default: '' },
  language: { type: String, default: 'cpp' },
  options: { type: Object, default: () => ({}) },
  height: { type: String, default: '400px' }
})

const emit = defineEmits(['update:modelValue'])

const container = ref(null)
let editor = null
let monaco = null

onMounted(async () => {
  monaco = await loadMonaco()
  if (container.value) {
    editor = monaco.editor.create(container.value, {
      value: props.modelValue,
      language: props.language,
      automaticLayout: true,
      minimap: { enabled: false },
      fontSize: 14,
      scrollBeyondLastLine: true,
      quickSuggestions: { other: true, comments: true, strings: true },
      suggestOnTriggerCharacters: true,
      acceptSuggestionOnEnter: 'on',
      ...props.options
    })

    editor.onDidChangeModelContent(() => {
      emit('update:modelValue', editor.getValue())
    })

    // 注册常用语言的基础自动补全
    registerBasicCompletions(monaco)
  }
})

function registerBasicCompletions(monaco) {
  const languages = ['cpp', 'java', 'python', 'javascript', 'c']
  const commonSnippets = {
    cpp: [
      { label: 'include', insertText: '#include <${1:header}>', doc: 'Include header file' },
      { label: 'main', insertText: 'int main(int argc, char* argv[]) {\n\t${1}\n\treturn 0;\n}', doc: 'Main function' },
      { label: 'cout', insertText: 'std::cout << ${1} << std::endl;', doc: 'Print to stdout' },
      { label: 'cin', insertText: 'std::cin >> ${1};', doc: 'Read from stdin' },
      { label: 'vector', insertText: 'std::vector<${1:int}> ${2:vec};', doc: 'Vector declaration' },
      { label: 'fori', insertText: 'for (int ${1:i} = 0; $1 < ${2:n}; $1++) {\n\t${3}\n}', doc: 'For loop' },
    ],
    java: [
      { label: 'psvm', insertText: 'public static void main(String[] args) {\n\t${1}\n}', doc: 'Main method' },
      { label: 'sout', insertText: 'System.out.println(${1});', doc: 'Print to stdout' },
      { label: 'fori', insertText: 'for (int ${1:i} = 0; $1 < ${2:n}; $1++) {\n\t${3}\n}', doc: 'For loop' },
    ],
    python: [
      { label: 'def', insertText: 'def ${1:func}(${2:params}):\n\t${3:pass}', doc: 'Function definition' },
      { label: 'fori', insertText: 'for ${1:i} in range(${2:n}):\n\t${3:pass}', doc: 'For loop' },
      { label: 'print', insertText: 'print(${1})', doc: 'Print to stdout' },
      { label: 'input', insertText: '${1:var} = input(${2:\'prompt: \'})', doc: 'Read input' },
      { label: 'class', insertText: 'class ${1:ClassName}:\n\tdef __init__(self${2:, params}):\n\t\t${3:pass}', doc: 'Class definition' },
    ],
    javascript: [
      { label: 'clg', insertText: 'console.log(${1});', doc: 'Console log' },
      { label: 'fn', insertText: 'function ${1:name}(${2:params}) {\n\t${3}\n}', doc: 'Function declaration' },
      { label: 'afn', insertText: 'const ${1:name} = (${2:params}) => {\n\t${3}\n}', doc: 'Arrow function' },
      { label: 'fori', insertText: 'for (let ${1:i} = 0; $1 < ${2:n}; $1++) {\n\t${3}\n}', doc: 'For loop' },
    ],
    c: [
      { label: 'include', insertText: '#include <${1:header}>', doc: 'Include header file' },
      { label: 'main', insertText: 'int main(int argc, char* argv[]) {\n\t${1}\n\treturn 0;\n}', doc: 'Main function' },
      { label: 'printf', insertText: 'printf("${1:%s}\\n", ${2:arg});', doc: 'Print formatted' },
      { label: 'scanf', insertText: 'scanf("${1:%d}", &${2:var});', doc: 'Read formatted input' },
      { label: 'fori', insertText: 'for (int ${1:i} = 0; $1 < ${2:n}; $1++) {\n\t${3}\n}', doc: 'For loop' },
    ],
  }

  languages.forEach(lang => {
    const snippets = commonSnippets[lang] || []
    if (snippets.length === 0) return
    monaco.languages.registerCompletionItemProvider(lang, {
      triggerCharacters: ['.', '#', '<'],
      provideCompletionItems: () => ({
        suggestions: snippets.map(s => ({
          label: s.label,
          kind: monaco.languages.CompletionItemKind.Snippet,
          insertText: s.insertText,
          insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
          documentation: s.doc,
        }))
      })
    })
  })
}

onBeforeUnmount(() => {
  if (editor) {
    editor.dispose()
  }
})

watch(() => props.language, async (newLang) => {
  if (editor && monaco) {
    const model = editor.getModel()
    if (model) {
      monaco.editor.setModelLanguage(model, newLang)
    }
  }
})

watch(() => props.modelValue, (newVal) => {
  if (editor && newVal !== editor.getValue()) {
    editor.setValue(newVal)
  }
})
</script>

<style scoped>
.monaco-editor-wrapper {
  width: 100%;
}
</style>
