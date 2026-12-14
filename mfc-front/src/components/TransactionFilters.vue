<script setup>
import { computed } from 'vue';
import BaseInput from './BaseInput.vue';
import { countActiveFilters } from '../utils/transactionFilters';

const props = defineProps({
  modelValue: { type: Object, required: true },
  categories: { type: Array, default: () => [] },
  visible: Boolean
});

const emit = defineEmits(['update:modelValue', 'clear']);

const typeOptions = [
  { value: 'INCOME', label: 'Receitas' },
  { value: 'EXPENSE', label: 'Despesas' }
];

const groupOptions = [
  { value: 'INSTALLMENT', label: 'Parceladas' },
  { value: 'RECURRING', label: 'Recorrentes' },
  { value: 'NONE', label: 'Avulsas' }
];

const availableCategories = computed(() =>
  props.categories.filter((category) => !props.modelValue.type || category.type === props.modelValue.type)
);

const selectedCategoryId = computed(() => {
  const categoryId = Number(props.modelValue.categoryId);
  return availableCategories.value.some((category) => category.id === categoryId) ? categoryId : '';
});

const activeCount = computed(() => countActiveFilters(props.modelValue));

function updateField(field, value) {
  emit('update:modelValue', { ...props.modelValue, [field]: value });
}

function updateType(type) {
  const category = props.categories.find((item) => item.id === Number(props.modelValue.categoryId));
  const keepsCategory = !type || !category || category.type === type;
  emit('update:modelValue', { ...props.modelValue, type, categoryId: keepsCategory ? props.modelValue.categoryId : '' });
}
</script>

<template>
  <transition name="fade">
    <div v-if="visible" class="mb-3 rounded-2xl border border-slate-100 bg-white p-4 shadow-sm dark:border-slate-700 dark:bg-slate-800">
      <div class="grid grid-cols-2 gap-3 lg:grid-cols-6">
        <div>
          <label for="transaction-filter-type" class="mb-2 ml-1 block text-[10px] font-black uppercase tracking-widest text-slate-400 dark:text-slate-500">Tipo</label>
          <div class="relative">
            <select id="transaction-filter-type" :value="modelValue.type" aria-label="Filtrar por tipo"
              class="w-full cursor-pointer appearance-none rounded-xl border border-slate-200 bg-slate-50 px-3 py-3 text-sm leading-6 font-bold text-slate-700 outline-none transition-all focus:ring-2 focus:ring-blue-500 dark:border-slate-600 dark:bg-slate-700 dark:text-slate-200"
              @change="updateType($event.target.value)">
              <option value="">Todos</option>
              <option v-for="option in typeOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
            </select>
            <font-awesome-icon icon="fa-solid fa-chevron-down" class="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-xs text-slate-300 dark:text-slate-500" />
          </div>
        </div>

        <div>
          <label for="transaction-filter-category" class="mb-2 ml-1 block text-[10px] font-black uppercase tracking-widest text-slate-400 dark:text-slate-500">Categoria</label>
          <div class="relative">
            <select id="transaction-filter-category" :value="selectedCategoryId" aria-label="Filtrar por categoria"
              class="w-full cursor-pointer appearance-none rounded-xl border border-slate-200 bg-slate-50 px-3 py-3 text-sm leading-6 font-bold text-slate-700 outline-none transition-all focus:ring-2 focus:ring-blue-500 dark:border-slate-600 dark:bg-slate-700 dark:text-slate-200"
              @change="updateField('categoryId', $event.target.value)">
              <option value="">Todas</option>
              <option v-for="category in availableCategories" :key="category.id" :value="category.id">{{ category.name }}</option>
            </select>
            <font-awesome-icon icon="fa-solid fa-chevron-down" class="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-xs text-slate-300 dark:text-slate-500" />
          </div>
        </div>

        <div class="col-span-2 lg:col-span-1">
          <label for="transaction-filter-group" class="mb-2 ml-1 block text-[10px] font-black uppercase tracking-widest text-slate-400 dark:text-slate-500">Lançamento</label>
          <div class="relative">
            <select id="transaction-filter-group" :value="modelValue.group" aria-label="Filtrar por tipo de lançamento"
              class="w-full cursor-pointer appearance-none rounded-xl border border-slate-200 bg-slate-50 px-3 py-3 text-sm leading-6 font-bold text-slate-700 outline-none transition-all focus:ring-2 focus:ring-blue-500 dark:border-slate-600 dark:bg-slate-700 dark:text-slate-200"
              @change="updateField('group', $event.target.value)">
              <option value="">Todos</option>
              <option v-for="option in groupOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
            </select>
            <font-awesome-icon icon="fa-solid fa-chevron-down" class="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-xs text-slate-300 dark:text-slate-500" />
          </div>
        </div>

        <BaseInput label="Valor mín. (R$)" aria-label="Filtrar por valor mínimo" :model-value="modelValue.minAmount" placeholder="0,00"
          inputmode="decimal" @update:model-value="updateField('minAmount', $event)" />
        <BaseInput label="Valor máx. (R$)" aria-label="Filtrar por valor máximo" :model-value="modelValue.maxAmount" placeholder="0,00"
          inputmode="decimal" @update:model-value="updateField('maxAmount', $event)" />

        <button v-if="activeCount" type="button" aria-label="Limpar filtros" @click="emit('clear')"
          class="col-span-2 flex items-center justify-center gap-2 self-end rounded-xl border border-dashed border-slate-200 py-3 text-[10px] leading-6 font-black uppercase tracking-widest text-slate-500 transition-colors hover:bg-slate-50 hover:text-rose-500 dark:border-slate-600 dark:text-slate-400 hover:dark:bg-slate-700 lg:col-span-1">
          <font-awesome-icon icon="fa-solid fa-xmark" class="text-sm" />
          Limpar
        </button>
      </div>
    </div>
  </transition>
</template>

<style scoped>
.fade-enter-active, .fade-leave-active { transition: opacity 0.2s ease, transform 0.2s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; transform: translateY(-4px); }
</style>
