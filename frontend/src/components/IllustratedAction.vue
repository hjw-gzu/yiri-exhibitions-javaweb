<script setup>
import { RouterLink } from 'vue-router';
defineProps({
  to: [String, Object],
  image: { type: String, default: '/art/city-scenes/cafe.jpg' },
  label: { type: String, required: true },
  description: String,
  compact: Boolean,
  disabled: Boolean,
});
</script>
<template>
  <component
    :is="to ? RouterLink : 'button'"
    :to="to || undefined"
    :type="to ? undefined : 'button'"
    :disabled="to ? undefined : disabled"
    :aria-label="label"
    :aria-description="description"
    class="illustrated-action"
    :class="{ 'illustrated-action-compact': compact }"
  >
    <img :src="image" alt="" width="96" height="96" />
    <span class="illustrated-action-copy">
      <strong>{{ label }}</strong>
      <span v-if="description">{{ description }}</span>
    </span>
    <svg class="action-arrow" viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true"><path d="M5 12h14M12 5l7 7-7 7" /></svg>
  </component>
</template>
