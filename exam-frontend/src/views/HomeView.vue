<template>
  <div class="home">
    <!-- Hero Section -->
    <div class="hero">
      <div class="hero-content">
        <h1 class="hero-title">在线程序设计考试平台</h1>
        <p class="hero-subtitle">高效、智能、便捷的编程学习与考试解决方案</p>
        <div class="hero-actions">
          <el-button v-if="!userStore.isLoggedIn" type="primary" size="large" @click="goToLogin">
            立即开始
          </el-button>
          <el-button v-else-if="userStore.userRole === 'STUDENT'" type="primary" size="large" @click="goToStudent">
            进入工作台
          </el-button>
          <el-button v-else-if="userStore.userRole === 'TEACHER'" type="primary" size="large" @click="goToTeacher">
            教师工作台
          </el-button>
          <el-button v-else type="primary" size="large" @click="goToAdmin">
            管理后台
          </el-button>
          <el-button size="large" @click="scrollToFeatures">了解更多</el-button>
        </div>
      </div>
      <div class="hero-decoration">
        <div class="code-preview">
          <div class="code-header">
            <span class="dot red"></span>
            <span class="dot yellow"></span>
            <span class="dot green"></span>
          </div>
          <pre class="code-content"><code><span class="keyword">def</span> <span class="function">hello_exam</span>():
    <span class="string">"""欢迎来到程序设计考试平台"""</span>
    features = [<span class="string">"在线编程"</span>, <span class="string">"自动评测"</span>, <span class="string">"智能分析"</span>]
    <span class="keyword">for</span> feature <span class="keyword">in</span> features:
        <span class="function">print</span>(<span class="string">f"✓ {feature}"</span>)
    <span class="keyword">return</span> <span class="string">"Ready to code!"</span></code></pre>
        </div>
      </div>
    </div>

    <!-- Features Section -->
    <div class="features" ref="featuresSection">
      <h2 class="section-title">平台功能</h2>
      <div class="features-grid">
        <div class="feature-card fade-in-up" @click="goToFeature('practice')">
          <div class="feature-icon blue">
            <el-icon :size="32"><Edit /></el-icon>
          </div>
          <h3>题目训练</h3>
          <p>海量编程题库，支持多种编程语言，随时随地刷题练习</p>
          <el-button type="primary" link v-if="userStore.userRole === 'STUDENT'" @click.stop="goToPractice">
            开始练习 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('exam')">
          <div class="feature-icon green">
            <el-icon :size="32"><DocumentChecked /></el-icon>
          </div>
          <h3>在线考试</h3>
          <p>支持多种题型，实时评测，防作弊机制，公平公正的考试环境</p>
          <el-button type="primary" link v-if="userStore.userRole === 'STUDENT'" @click.stop="goToStudent">
            参加考试 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('judge')">
          <div class="feature-icon orange">
            <el-icon :size="32"><Cpu /></el-icon>
          </div>
          <h3>自动评测</h3>
          <p>基于 Judge0 的代码评测引擎，支持多语言，秒级返回结果</p>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('analysis')">
          <div class="feature-icon purple">
            <el-icon :size="32"><TrendCharts /></el-icon>
          </div>
          <h3>成绩分析</h3>
          <p>详细的成绩统计和分析，帮助了解学习进度和薄弱环节</p>
          <el-button type="primary" link v-if="userStore.userRole === 'STUDENT'" @click.stop="goToResults">
            查看成绩 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('wrong-questions')">
          <div class="feature-icon red">
            <el-icon :size="32"><DocumentRemove /></el-icon>
          </div>
          <h3>错题本</h3>
          <p>自动收集错题，添加笔记，温故知新，查漏补缺</p>
          <el-button type="primary" link v-if="userStore.userRole === 'STUDENT'" @click.stop="goToWrongQuestions">
            查看错题 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('analytics')">
          <div class="feature-icon purple">
            <el-icon :size="32"><TrendCharts /></el-icon>
          </div>
          <h3>学习分析</h3>
          <p>学习进度可视化，知识点掌握分析，成绩趋势追踪</p>
          <el-button type="primary" link v-if="userStore.userRole === 'STUDENT'" @click.stop="goToAnalytics">
            查看分析 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('teacher')">
          <div class="feature-icon red">
            <el-icon :size="32"><User /></el-icon>
          </div>
          <h3>教师管理</h3>
          <p>题库管理、考试组织、成绩导出，一站式教学管理工具</p>
          <el-button type="primary" link v-if="userStore.userRole === 'TEACHER' || userStore.userRole === 'SUPER_ADMIN'" @click.stop="goToTeacher">
            进入管理 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="feature-card fade-in-up" @click="goToFeature('admin')">
          <div class="feature-icon cyan">
            <el-icon :size="32"><Setting /></el-icon>
          </div>
          <h3>系统管理</h3>
          <p>用户管理、权限控制、系统配置，全面的后台管理功能</p>
          <el-button type="primary" link v-if="userStore.userRole === 'SUPER_ADMIN'" @click.stop="goToAdmin">
            系统设置 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
      </div>
    </div>

    <!-- Stats Section -->
    <div class="stats fade-in-up">
      <div class="stats-content">
        <div class="stat-item">
          <div class="stat-number">1000+</div>
          <div class="stat-label">编程题目</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">50+</div>
          <div class="stat-label">支持语言</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">10万+</div>
          <div class="stat-label">用户选择</div>
        </div>
        <div class="stat-item">
          <div class="stat-number">99.9%</div>
          <div class="stat-label">系统稳定性</div>
        </div>
      </div>
    </div>

    <!-- User Types Section -->
    <div class="user-types">
      <h2 class="section-title">适合人群</h2>
      <div class="user-types-grid">
        <div class="user-type-card fade-in-up">
          <el-icon :size="48" class="icon-student"><Reading /></el-icon>
          <h3>学生</h3>
          <ul>
            <li>在线刷题练习</li>
            <li>参加编程考试</li>
            <li>查看成绩分析</li>
            <li>代码自动评测</li>
          </ul>
          <el-button v-if="!userStore.isLoggedIn" type="primary" @click="goToLogin">学生登录</el-button>
          <el-button v-else-if="userStore.userRole === 'STUDENT'" type="primary" @click="goToStudent">进入工作台</el-button>
        </div>
        <div class="user-type-card fade-in-up">
          <el-icon :size="48" class="icon-teacher"><School /></el-icon>
          <h3>教师</h3>
          <ul>
            <li>题库管理</li>
            <li>考试组织</li>
            <li>成绩统计</li>
            <li>学生管理</li>
          </ul>
          <el-button v-if="userStore.userRole === 'TEACHER' || userStore.userRole === 'SUPER_ADMIN'" type="success" @click="goToTeacher">教师工作台</el-button>
          <el-button v-else type="success" disabled>需要教师权限</el-button>
        </div>
        <div class="user-type-card fade-in-up">
          <el-icon :size="48" class="icon-admin"><Monitor /></el-icon>
          <h3>管理员</h3>
          <ul>
            <li>用户管理</li>
            <li>权限配置</li>
            <li>系统监控</li>
            <li>数据管理</li>
          </ul>
          <el-button v-if="userStore.userRole === 'SUPER_ADMIN'" type="warning" @click="goToAdmin">管理后台</el-button>
          <el-button v-else type="warning" disabled>需要管理员权限</el-button>
        </div>
      </div>
    </div>

    <!-- Footer -->
    <div class="footer">
      <div class="footer-content">
        <p class="footer-brand">在线程序设计考试平台</p>
        <p class="footer-copy">© 2026 在线程序设计考试平台 | 基于 Vue 3 + Spring Boot 开发</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import {
  Edit, DocumentChecked, Cpu, TrendCharts, User, Setting,
  ArrowRight, Reading, School, Monitor, DocumentRemove
} from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()
const featuresSection = ref(null)

const goToLogin = () => router.push('/login')
const goToStudent = () => router.push('/student')
const goToTeacher = () => router.push('/teacher')
const goToAdmin = () => router.push('/admin')
const goToPractice = () => router.push('/practice')
const goToResults = () => {
  router.push('/student')
  // 可以添加参数或状态来直接显示成绩标签
}
const goToWrongQuestions = () => router.push('/wrong-questions')
const goToAnalytics = () => router.push('/analytics')

const scrollToFeatures = () => {
  featuresSection.value?.scrollIntoView({ behavior: 'smooth' })
}

const goToFeature = (feature) => {
  switch (feature) {
    case 'practice':
      if (userStore.userRole === 'STUDENT') {
        router.push('/practice')
      }
      break
    case 'exam':
      if (userStore.userRole === 'STUDENT') {
        router.push('/student')
      }
      break
    case 'teacher':
      if (userStore.userRole === 'TEACHER' || userStore.userRole === 'SUPER_ADMIN') {
        router.push('/teacher')
      }
      break
    case 'admin':
      if (userStore.userRole === 'SUPER_ADMIN') {
        router.push('/admin')
      }
      break
    case 'wrong-questions':
      if (userStore.userRole === 'STUDENT') {
        router.push('/wrong-questions')
      }
      break
    case 'analytics':
      if (userStore.userRole === 'STUDENT') {
        router.push('/analytics')
      }
      break
  }
}

onMounted(() => {
  const observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add('visible')
          observer.unobserve(entry.target)
        }
      })
    },
    { threshold: 0.1 }
  )

  document.querySelectorAll('.fade-in-up').forEach((el) => {
    observer.observe(el)
  })
})
</script>

<style scoped>
.home {
  /* Code editor colors (local, not in design system) */
  --color-dark-surface: #1e1e1e;
  --color-text-white: #fff;
  --color-text-white-secondary: rgba(255, 255, 255, 0.8);
  --color-text-white-muted: rgba(255, 255, 255, 0.7);
  --color-text-white-dim: rgba(255, 255, 255, 0.6);
  --color-code-text: #d4d4d4;
  --color-code-keyword: #569cd6;
  --color-code-function: #dcdcaa;
  --color-code-string: #ce9178;
  --color-dot-red: #ff5f56;
  --color-dot-yellow: #ffbd2e;
  --color-dot-green: #27c93f;

  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* Hero Section */
.hero {
  background: var(--gradient-header);
  background-size: 200% 200%;
  animation: heroGradientShift 8s ease infinite;
  color: var(--color-text-white);
  padding: var(--spacing-20) var(--spacing-5);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--spacing-16);
  min-height: 80vh;
}

@keyframes heroGradientShift {
  0% { background-position: 0% 50%; }
  50% { background-position: 100% 50%; }
  100% { background-position: 0% 50%; }
}

.hero-content {
  max-width: 600px;
}

.hero-title {
  font-size: 48px;
  font-weight: var(--font-weight-bold);
  margin-bottom: var(--spacing-5);
  line-height: 1.2;
}

.hero-subtitle {
  font-size: var(--font-size-xl);
  color: var(--color-text-white-secondary);
  margin-bottom: var(--spacing-10);
}

.hero-actions {
  display: flex;
  gap: var(--spacing-4);
}

.hero-decoration {
  flex-shrink: 0;
  width: 45%;
  max-width: 500px;
}

.code-preview {
  background: var(--color-dark-surface);
  border-radius: var(--radius-lg);
  padding: var(--spacing-5);
  width: 100%;
  box-shadow: var(--shadow-xl);
}

.code-header {
  display: flex;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-4);
}

.dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
}

.dot.red { background: var(--color-dot-red); }
.dot.yellow { background: var(--color-dot-yellow); }
.dot.green { background: var(--color-dot-green); }

.code-content {
  margin: 0;
  font-family: 'Fira Code', 'Consolas', monospace;
  font-size: var(--font-size-base);
  line-height: 1.6;
  color: var(--color-code-text);
}

.keyword { color: var(--color-code-keyword); }
.function { color: var(--color-code-function); }
.string { color: var(--color-code-string); }

/* Features Section */
.features {
  padding: var(--spacing-20) var(--spacing-5);
  background: var(--color-bg-secondary);
}

.section-title {
  text-align: center;
  font-size: var(--font-size-4xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-16);
}

.features-grid {
  max-width: 1200px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: var(--spacing-8);
}

.feature-card {
  background: var(--color-bg-primary);
  border-radius: var(--radius-xl);
  padding: var(--spacing-8);
  box-shadow: var(--shadow-lg);
  transition: all var(--transition-base);
  cursor: pointer;
}

.feature-card:hover {
  transform: translateY(-8px);
  box-shadow: var(--shadow-xl);
}

.feature-icon {
  width: 64px;
  height: 64px;
  border-radius: var(--radius-xl);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: var(--spacing-5);
  color: var(--color-text-white);
}

.feature-icon.blue { background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-primary-light-3) 100%); }
.feature-icon.green { background: linear-gradient(135deg, var(--color-success) 0%, var(--color-success-light-3) 100%); }
.feature-icon.orange { background: linear-gradient(135deg, var(--color-warning) 0%, var(--color-warning-light-3) 100%); }
.feature-icon.purple { background: linear-gradient(135deg, var(--color-accent) 0%, var(--color-accent-light-3) 100%); }
.feature-icon.red { background: linear-gradient(135deg, var(--color-danger) 0%, var(--color-danger-light-3) 100%); }
.feature-icon.cyan { background: linear-gradient(135deg, var(--color-cyan) 0%, var(--color-cyan-light-3) 100%); }

.feature-card h3 {
  font-size: 22px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
}

.feature-card p {
  color: var(--color-text-regular);
  line-height: 1.6;
  margin-bottom: var(--spacing-4);
}

/* Stats Section */
.stats {
  background: var(--gradient-header);
  padding: var(--spacing-16) var(--spacing-5);
}

.stats-content {
  max-width: 1000px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: var(--spacing-10);
  text-align: center;
}

.stat-number {
  font-size: 48px;
  font-weight: var(--font-weight-bold);
  color: var(--color-text-white);
  margin-bottom: var(--spacing-2);
  transition: transform var(--transition-base);
  cursor: default;
}

.stat-number:hover {
  transform: scale(1.08);
}

.stat-label {
  font-size: var(--font-size-md);
  color: var(--color-text-white-muted);
}

/* User Types Section */
.user-types {
  padding: var(--spacing-20) var(--spacing-5);
  background: var(--color-bg-primary);
}

.user-types-grid {
  max-width: 1000px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: var(--spacing-8);
}

.user-type-card {
  background: var(--color-bg-secondary);
  border-radius: var(--radius-xl);
  padding: var(--spacing-10);
  text-align: center;
  transition: all var(--transition-base);
}

.user-type-card:hover {
  background: var(--color-bg-primary);
  box-shadow: var(--shadow-lg);
}

.user-type-card h3 {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: var(--spacing-5) 0;
}

.user-type-card ul {
  list-style: none;
  padding: 0;
  margin: 0 0 var(--spacing-6) 0;
}

.user-type-card li {
  color: var(--color-text-regular);
  padding: var(--spacing-2) 0;
  position: relative;
  padding-left: var(--spacing-5);
}

.user-type-card li::before {
  content: '✓';
  position: absolute;
  left: 0;
  color: var(--color-success);
  font-weight: bold;
}

.icon-student {
  color: var(--color-primary);
}

.icon-teacher {
  color: var(--color-success);
}

.icon-admin {
  color: var(--color-warning);
}

/* Footer */
.footer {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  text-align: center;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.footer-content {
  max-width: 600px;
  margin: 0 auto;
}

.footer-brand {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-white);
  margin-bottom: var(--spacing-2);
}

.footer-copy {
  font-size: var(--font-size-base);
  color: var(--color-text-white-dim);
}

/* Scroll Animations */
.fade-in-up {
  opacity: 0;
  transform: translateY(30px);
  transition: opacity var(--transition-slow), transform var(--transition-slow);
}

.fade-in-up.visible {
  opacity: 1;
  transform: translateY(0);
}

/* Responsive */
@media (max-width: 768px) {
  .hero {
    flex-direction: column;
    padding: var(--spacing-10) var(--spacing-5);
  }

  .hero-title {
    font-size: 32px;
  }

  .hero-decoration {
    width: 100%;
    max-width: 400px;
  }

  .hero-actions {
    flex-direction: column;
  }

  .features-grid {
    grid-template-columns: 1fr;
  }

  .stats-content {
    grid-template-columns: repeat(2, 1fr);
  }

  .stat-number {
    font-size: 32px;
  }
}
</style>
