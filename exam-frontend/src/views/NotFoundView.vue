<template>
  <div class="not-found">
    <h1>404</h1>
    <p>页面不存在</p>
    <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
  </div>
</template>

<style scoped>
.not-found {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
  color: #909399;
}
.not-found h1 {
  font-size: 120px;
  margin: 0;
  color: #409eff;
}
.not-found p {
  font-size: 18px;
  margin: 16px 0 32px;
}
</style>
