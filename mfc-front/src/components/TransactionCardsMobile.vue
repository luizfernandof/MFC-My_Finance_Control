<script setup>
defineProps(['transactions']);
defineEmits(['edit', 'delete']);

function formatDate(dateString) {
  const [year, month, day] = dateString.split('-');
  return `${day}/${month}/${year}`;
}
</script>

<template>
  <div class="space-y-3 mb-4">
    <div v-for="t in transactions" :key="t.id" class="bg-white dark:bg-slate-800 p-4 rounded-2xl shadow-sm border border-slate-50 dark:border-slate-700 flex justify-between items-center">
      <div class="flex flex-col">
        <span class="text-[9px] font-bold text-slate-500 dark:text-slate-400 uppercase leading-none mb-1">{{ formatDate(t.date) }}</span>
        <span class="text-xs font-black text-slate-700 dark:text-slate-200 leading-tight">{{ t.description }}</span>
        <span class="text-[9px] font-black text-blue-600 dark:text-blue-400 uppercase mt-1 tracking-tighter">{{ t.categoryName }}</span>
      </div>
      <div class="flex flex-col items-end gap-2">
        <span :class="t.type === 'INCOME' ? 'text-emerald-700 dark:text-emerald-400' : 'text-rose-700 dark:text-rose-400'" class="font-black text-xs">
          {{ t.type === 'INCOME' ? '+' : '-' }} R$ {{ t.amount.toFixed(2) }}
        </span>
        <div class="flex gap-1">
          <button @click="$emit('edit', t)" :aria-label="`Editar ${t.description}`" class="inline-flex min-h-11 min-w-11 items-center justify-center text-blue-600 dark:text-blue-400 text-sm">
            <font-awesome-icon icon="fa-solid fa-pen-to-square" />
          </button>
          <button @click="$emit('delete', t)" :aria-label="`Excluir ${t.description}`" class="inline-flex min-h-11 min-w-11 items-center justify-center text-rose-500 dark:text-rose-400 text-sm">
            <font-awesome-icon icon="fa-solid fa-trash-can" />
          </button>
        </div>
      </div>
    </div>
  </div>
</template>