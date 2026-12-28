<script setup>
/**
 * 全站外壳：报头（品牌 + 编号导航 + 用户）与页脚。
 *
 * 导航项由各端首页传入，编号（01、02…）由组件按顺序生成，
 * 新增模块不需要手写序号；窄屏时导航横向滚动并做右缘渐隐。
 *
 * mobileTabBar：顾客端在手机视口（<720px）把导航转为底部固定 TabBar，
 * 对齐移动预约类小程序的主导航习惯；管理端/店员端桌面为主，不启用。
 */
import { computed } from 'vue'
import { useUserStore } from '../store/user'
import { monthName } from '../utils/date'

const props = defineProps({
  nav: {
    type: Array,
    default: () => []
  },
  active: {
    type: String,
    default: ''
  },
  roleLabel: {
    type: String,
    default: ''
  },
  mobileTabBar: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:active', 'logout'])

const userStore = useUserStore()

const displayName = computed(
  () => userStore.userInfo?.realName || userStore.userInfo?.username || ''
)

const numbered = computed(() =>
  props.nav.map((item, index) => ({
    ...item,
    index: String(index + 1).padStart(2, '0')
  }))
)

const today = new Date()
const dateStamp = computed(() => {
  const month = String(today.getMonth() + 1).padStart(2, '0')
  const day = String(today.getDate()).padStart(2, '0')
  const weekday = ['日', '一', '二', '三', '四', '五', '六'][today.getDay()]
  return `${month}.${day} 周${weekday}`
})

const seasonStamp = computed(() => `${today.getFullYear()} ${monthName(today)}`)
</script>

<template>
  <div class="shell" :class="{ 'has-tabbar': mobileTabBar }">
    <header class="shell-bar">
      <div class="shell-inner">
        <div class="brand">
          <span class="brand-mark" aria-hidden="true">指</span>
          <span class="brand-text">
            <span class="brand-name">指间预约</span>
            <span class="brand-sub">ONE FINGER STUDIO</span>
          </span>
        </div>

        <nav class="shell-nav" aria-label="主导航">
          <button
            v-for="item in numbered"
            :key="item.key"
            type="button"
            class="nav-item"
            :class="{ 'is-active': item.key === active }"
            :aria-current="item.key === active ? 'page' : undefined"
            @click="emit('update:active', item.key)"
          >
            <span class="nav-index mono">{{ item.index }}</span>
            <span class="nav-label">{{ item.label }}</span>
          </button>
        </nav>

        <div class="shell-user">
          <span class="shell-date mono">{{ dateStamp }}</span>
          <span class="shell-divider" aria-hidden="true"></span>
          <span class="shell-person">
            <span class="shell-name">{{ displayName }}</span>
            <span v-if="roleLabel && roleLabel !== displayName" class="shell-role">{{ roleLabel }}</span>
          </span>
          <button type="button" class="logout-link" @click="emit('logout')">退出</button>
        </div>
      </div>
    </header>

    <main class="shell-main">
      <slot />
    </main>

    <footer class="shell-foot">
      <span class="mono">ONE FINGER · {{ seasonStamp }}</span>
      <span class="mono">预约制美甲管理系统</span>
    </footer>

    <!-- 手机端底部 TabBar：仅启用 mobileTabBar 的端（顾客）在 <720px 显示 -->
    <nav v-if="mobileTabBar" class="mobile-tabbar" aria-label="底部导航">
      <button
        v-for="item in numbered"
        :key="item.key"
        type="button"
        class="tabbar-item"
        :class="{ 'is-active': item.key === active }"
        :aria-current="item.key === active ? 'page' : undefined"
        @click="emit('update:active', item.key)"
      >
        <span class="tabbar-index mono">{{ item.index }}</span>
        <span class="tabbar-label">{{ item.label }}</span>
      </button>
      <button type="button" class="tabbar-item tabbar-logout" @click="emit('logout')">
        <span class="tabbar-label">退出</span>
      </button>
    </nav>
  </div>
</template>

<style scoped>
.shell {
  display: flex;
  min-height: 100vh;
  flex-direction: column;
}

.shell-bar {
  position: sticky;
  top: 0;
  z-index: 40;
  border-bottom: 1px solid var(--line);
  /* 不透明纸面：吸顶时下方内容不应透出来（周表表头曾在此处「透字」） */
  background: var(--paper);
}

.shell-inner {
  display: flex;
  align-items: center;
  gap: var(--s6);
  width: 100%;
  max-width: var(--shell-max);
  margin: 0 auto;
  padding: 0 var(--s6);
  height: 68px;
}

/* ---- 品牌 ---- */

.brand {
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--s3);
}

.brand-mark {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  background: var(--ink);
  color: var(--paper-raised);
  font-family: var(--font-display);
  font-size: 16px;
  line-height: 1;
}

.brand-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-name {
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 500;
  letter-spacing: 0.16em;
  line-height: 1.1;
}

.brand-sub {
  color: var(--ink-4);
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.24em;
  line-height: 1;
}

/* ---- 导航：编号 + 小字，当前项用朱砂细线 ---- */

.shell-nav {
  display: flex;
  flex: 1 1 auto;
  align-items: stretch;
  gap: var(--s5);
  height: 100%;
  overflow-x: auto;
  scrollbar-width: none;
}

.shell-nav::-webkit-scrollbar {
  display: none;
}

.nav-item {
  position: relative;
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--ink-3);
  cursor: pointer;
  font-family: var(--font-ui);
  font-size: 13px;
  letter-spacing: 0.06em;
  white-space: nowrap;
  transition: color var(--dur-1) var(--ease);
}

.nav-item:hover {
  color: var(--ink);
}

.nav-item.is-active {
  color: var(--ink);
}

.nav-item::after {
  position: absolute;
  bottom: 18px;
  left: 0;
  width: 0;
  height: 1.5px;
  background: var(--lacquer);
  content: "";
  transition: width var(--dur-2) var(--ease);
}

.nav-item.is-active::after {
  width: 100%;
}

.nav-index {
  color: var(--ink-4);
  font-size: 9px;
  letter-spacing: 0.08em;
}

.nav-item.is-active .nav-index {
  color: var(--lacquer);
}

/* ---- 右侧 ---- */

.shell-user {
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--s3);
  height: 100%;
}

.shell-date {
  color: var(--ink-4);
  font-size: 10px;
  letter-spacing: 0.14em;
}

.shell-divider {
  width: 1px;
  height: 14px;
  background: var(--line);
}

.shell-person {
  display: flex;
  align-items: baseline;
  gap: var(--s2);
}

.shell-name {
  font-size: 13px;
  letter-spacing: 0.04em;
}

.shell-role {
  color: var(--ink-4);
  font-size: 11px;
  letter-spacing: 0.08em;
}

.logout-link {
  padding: 0 0 2px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--ink-3);
  cursor: pointer;
  font-family: var(--font-ui);
  font-size: 12px;
  letter-spacing: 0.06em;
  transition: border-color var(--dur-1) var(--ease), color var(--dur-1) var(--ease);
}

.logout-link:hover {
  border-bottom-color: var(--lacquer);
  color: var(--ink);
}

/* ---- 主体 ---- */

.shell-main {
  flex: 1 1 auto;
  width: 100%;
  max-width: var(--shell-max);
  margin: 0 auto;
  padding: var(--s6) var(--s6) var(--s8);
}

.shell-foot {
  display: flex;
  justify-content: space-between;
  max-width: var(--shell-max);
  width: 100%;
  margin: 0 auto;
  padding: var(--s4) var(--s6) var(--s6);
  border-top: 1px solid var(--line);
  color: var(--ink-4);
  font-size: 9px;
  letter-spacing: 0.16em;
}

@media (max-width: 960px) {
  .shell-inner {
    flex-wrap: wrap;
    gap: var(--s3);
    height: auto;
    padding: var(--s3) var(--s4);
  }

  .shell-nav {
    order: 3;
    width: 100%;
    gap: var(--s4);
    padding-bottom: 2px;
    mask-image: linear-gradient(to right, #000 88%, transparent 100%);
  }

  .nav-item::after {
    bottom: -1px;
  }

  .shell-date,
  .shell-divider {
    display: none;
  }

  .shell-user {
    margin-left: auto;
  }

  .shell-main {
    padding: var(--s4) var(--s4) var(--s7);
  }

  .shell-foot {
    padding: var(--s3) var(--s4) var(--s5);
  }
}

/* ---- 手机底部 TabBar（顾客端，<720px） ----
 * 与顶部横向滚动导航不同，TabBar 固定在视口底部、等分 4 格以内，
 * 当前项用朱砂短线 + 加重文字，贴合移动预约小程序的习惯。
 */
.mobile-tabbar {
  display: none;
}

@media (max-width: 719px) {
  .mobile-tabbar {
    position: fixed;
    bottom: 0;
    left: 0;
    right: 0;
    z-index: 50;
    display: flex;
    align-items: stretch;
    border-top: 1px solid var(--line);
    background: var(--paper-raised);
    /* 适配 iOS 底部安全区 */
    padding-bottom: env(safe-area-inset-bottom, 0);
  }

  .tabbar-item {
    position: relative;
    display: flex;
    flex: 1 1 0;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    padding: 10px 0 8px;
    border: 0;
    background: transparent;
    color: var(--ink-3);
    cursor: pointer;
    font-family: var(--font-ui);
  }

  .tabbar-index {
    color: var(--ink-4);
    font-size: 8px;
    letter-spacing: 0.12em;
  }

  .tabbar-label {
    font-size: 12px;
    letter-spacing: 0.06em;
  }

  .tabbar-item.is-active {
    color: var(--ink);
  }

  .tabbar-item.is-active .tabbar-index {
    color: var(--lacquer);
  }

  .tabbar-item.is-active::after {
    position: absolute;
    top: 0;
    left: 50%;
    width: 28px;
    height: 2px;
    background: var(--lacquer);
    content: "";
    transform: translateX(-50%);
  }

  .tabbar-logout {
    flex: 0 0 64px;
    justify-content: center;
  }

  /* 启用 TabBar 的端：隐藏顶部导航与页脚，主内容留出底部空间 */
  .has-tabbar .shell-nav,
  .has-tabbar .shell-foot {
    display: none;
  }

  .has-tabbar .shell-main {
    padding-bottom: calc(72px + env(safe-area-inset-bottom, 0));
  }
}
</style>
