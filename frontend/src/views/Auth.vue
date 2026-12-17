<script setup>
import { computed, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { request, setSession } from '../api';
import ArtImage from '../components/ArtImage.vue';
const route = useRoute();
const router = useRouter();
const registering = computed(() => route.path === '/register');
const form = ref({ username: '', displayName: '', password: '', confirmation: '' });
const busy = ref(false);
const error = ref('');
const notice = ref('');
const visible = ref(false);
watch(
  () => route.path,
  () => {
    error.value = '';
    form.value.password = '';
    form.value.confirmation = '';
    visible.value = false;
  }
);
async function submit() {
  if (busy.value) return;
  error.value = '';
  notice.value = '';
  const username = form.value.username.trim();
  if (!username || !form.value.password) {
    error.value = '请填写账号和密码。';
    return;
  }
  if (registering.value) {
    if (!/^[A-Za-z0-9_]{3,64}$/.test(username)) {
      error.value = '账号须为 3 至 64 位字母、数字或下划线。';
      return;
    }
    if (!form.value.displayName.trim()) {
      error.value = '请填写希望大家看到的名字。';
      return;
    }
    if (form.value.password !== form.value.confirmation) {
      error.value = '两次输入的密码不一致。';
      return;
    }
    if (
      form.value.password.length < 8 ||
      form.value.password.length > 64 ||
      new TextEncoder().encode(form.value.password).length > 72
    ) {
      error.value = '密码须为 8 至 64 个字符，UTF-8 编码后不超过 72 字节。';
      return;
    }
  }
  busy.value = true;
  try {
    if (registering.value) {
      await request('/auth/register', {
        method: 'POST',
        body: {
          username,
          displayName: form.value.displayName.trim(),
          password: form.value.password,
        },
      });
      await router.replace({path:'/login',query:{redirect:route.query.redirect}});
      notice.value = '注册成功，你已成为作品提供者。请登录进入工作台。';
    } else {
      const data = await request('/auth/login', {
        method: 'POST',
        body: { username, password: form.value.password },
      });
      setSession(data);
      const requested = route.query.redirect;
      const next =
        typeof requested === 'string' &&
        (/^\/(?:workspace|studio)(?:\?|$)/.test(requested) ||
          /^\/studio\/exhibitions\/\d+\/plan(?:\?|$)/.test(requested) ||
          /^\/loans\/\d+(?:\?|$)/.test(requested))
          ? requested
          : '/workspace';
      form.value.password = '';
      await router.replace(next);
    }
  } catch (err) {
    error.value = err.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="auth-page shell">
    <section class="auth-art">
      <ArtImage variant="window" decorative eager />
      <div class="auth-art-overlay">
        <h1>
          在日常里，
          <br />
          为作品留一盏灯。
        </h1>
        <p>每一次展出，都从一次相遇开始。</p>
      </div>
      <span class="auth-art-credit">原创城市插画</span>
    </section>
    <section class="auth-form-panel">
      <h2>{{ registering ? '你好，新的相遇。' : route.query.redirect === '/studio?start=1' ? '登录，开始策展' : '欢迎回到一日。' }}</h2>
      <p class="auth-subtitle">
        {{
          registering
            ? '创建作品提供者账号，让下一场展览从这里开始。'
            : route.query.redirect === '/studio?start=1'
            ? '策展人可新建展览。新注册用户可作为作品提供者申请参展，策展权限由管理员分配。'
            : '登录你的账号，继续照顾作品的每一程。'
        }}
      </p>
      <form @submit.prevent="submit" class="auth-form">
        <div v-if="registering" class="form-field">
          <label for="display-name">你的名字</label>
          <input
            id="display-name"
            v-model="form.displayName"
            autocomplete="nickname"
            placeholder="展览中希望被看见的名字"
            maxlength="80"
            required
            :disabled="busy"
          />
        </div>
        <div class="form-field">
          <label for="username">登录账号</label>
          <input
            id="username"
            v-model="form.username"
            autocomplete="username"
            :placeholder="registering ? '3–64 位字母、数字或下划线' : '请输入登录账号'"
            :minlength="registering ? 3 : undefined"
            maxlength="64"
            required
            :disabled="busy"
          />
        </div>
        <div class="form-field">
          <label for="password">密码</label>
          <div class="password-field">
            <input
              id="password"
              v-model="form.password"
              :type="visible ? 'text' : 'password'"
              :autocomplete="registering ? 'new-password' : 'current-password'"
              :placeholder="registering ? '至少 8 个字符' : '请输入密码'"
              :minlength="registering ? 8 : undefined"
              :maxlength="registering ? 64 : 128"
              required
              :disabled="busy"
            />
            <button
              type="button"
              :aria-label="visible ? '隐藏密码' : '显示密码'"
              @click="visible = !visible"
            >
              {{ visible ? '隐藏' : '显示' }}
            </button>
          </div>
        </div>
        <div v-if="registering" class="form-field">
          <label for="confirm-password">确认密码</label>
          <input
            id="confirm-password"
            v-model="form.confirmation"
            :type="visible ? 'text' : 'password'"
            autocomplete="new-password"
            placeholder="再次输入密码"
            required
            :disabled="busy"
          />
        </div>
        <p v-if="error" class="form-message is-error" role="alert">{{ error }}</p>
        <p v-if="notice" class="form-message is-success" role="status">{{ notice }}</p>
        <p v-if="route.query.expired && !notice && !error" class="form-message" role="status">
          登录已失效，请重新登录。
        </p>
        <button class="btn auth-submit" type="submit" :disabled="busy">
          <span>{{ busy ? '请稍候…' : registering ? '创建账号' : '登录工作台' }}</span>
          <span aria-hidden="true">↗</span>
        </button>
      </form>
      <p class="auth-switch">
        {{ registering ? '已经有账号？' : '第一次来到一日？' }}
        <RouterLink :to="{path:registering ? '/login' : '/register',query:{redirect:route.query.redirect}}">
          {{ registering ? '登录' : '创建账号' }} ↗
        </RouterLink>
      </p>
      <div class="auth-footnote">
        <span class="tiny-dot"></span>
        {{
          registering
            ? '公开注册为作品提供者。其他工作角色由管理员分配。'
            : '账号权限取决于你的角色与参与的展览。'
        }}
      </div>
    </section>
  </div>
</template>
