<script setup>
import { ref, computed, onBeforeUnmount, onMounted, watch } from 'vue';
import api from '../services/api';
import { useBreakpoint } from '../composables/useBreakpoint';

import TransactionTableDesktop from '../components/TransactionTableDesktop.vue';
import TransactionCardsMobile from '../components/TransactionCardsMobile.vue';
import TransactionFilters from '../components/TransactionFilters.vue';
import TransactionModal from '../components/TransactionModal.vue';
import ConfirmModal from '../components/ConfirmModal.vue';
import GroupDeleteModal from '../components/GroupDeleteModal.vue';
import PaginationControls from '../components/PaginationControls.vue';
import { months, years } from '../composables/usePeriodOptions';
import { getApiErrorMessage } from '../utils/apiError';
import { parsePageResponse } from '../utils/page';
import {
  buildTransactionParams, countActiveFilters, emptyTransactionFilters, formatPeriodLabel, periodModes
} from '../utils/transactionFilters';

const { isMobile } = useBreakpoint();

const transactions = ref([]);
const categories = ref([]);
const selectedMonth = ref(new Date().getMonth() + 1);
const selectedYear = ref(new Date().getFullYear());
const searchTerm = ref('');

const periodMode = ref('month');
const startDate = ref('');
const endDate = ref('');
const showFilters = ref(false);
const filters = ref(emptyTransactionFilters());
const activeFilterCount = computed(() => countActiveFilters(filters.value));
const periodLabel = computed(() => periodMode.value === 'month'
  ? `${months[selectedMonth.value - 1].label} ${selectedYear.value}`
  : formatPeriodLabel(startDate.value, endDate.value));
const minDate = `${years[years.length - 1]}-01-01`;
const maxDate = `${years[0]}-12-31`;
const emptyMessage = computed(() => {
  if (activeFilterCount.value) return 'Nenhuma transação encontrada para os filtros aplicados neste período.';
  if (searchTerm.value.trim()) return 'Nenhuma transação encontrada para a busca neste período.';
  return 'Nenhuma transação encontrada para este período.';
});

const selectedSort = ref('date,desc');
const sortOptions = [
  { value: 'date,desc', label: 'Data (recente)' },
  { value: 'date,asc', label: 'Data (antiga)' },
  { value: 'amount,asc', label: 'Valor (menor)' },
  { value: 'amount,desc', label: 'Valor (maior)' }
];

const currentPage = ref(0);
const pageSize = ref(10);
const totalElements = ref(0);
const totalPages = ref(0);

const loading = ref(false);
const showFormModal = ref(false);
const isEditing = ref(false);
const apiErrorMessage = ref('');
const showConfirmModal = ref(false);
const showGroupDeleteModal = ref(false);
const transactionToDelete = ref(null);
const loadError = ref('');
let requestSequence = 0;
let reloadDebounce;

const initialForm = {
  id: null, description: '', amount: '', date: new Date().toISOString().split('T')[0],
  type: '', categoryId: '', installments: 1, recurring: false, occurrences: 12
};
const transactionForm = ref({ ...initialForm });

async function fetchCategories() {
  try {
    const responseCategories = await api.get('/categories/options');
    categories.value = responseCategories.data || [];
	  } catch (e) {
	    loadError.value = getApiErrorMessage(e, 'Não foi possível carregar as categorias.');
  }
}

async function fetchTransactions() {
	  const requestId = ++requestSequence;
	  loading.value = true;
	  loadError.value = '';
  try {
    const params = buildTransactionParams({
      periodMode: periodMode.value,
      month: selectedMonth.value,
      year: selectedYear.value,
      startDate: startDate.value,
      endDate: endDate.value,
      search: searchTerm.value,
      filters: filters.value,
      page: currentPage.value,
      size: pageSize.value,
      sort: selectedSort.value
    });

    const responseTransactions = await api.get('/transactions', { params });

	    if (requestId !== requestSequence) return;
	    const page = parsePageResponse(responseTransactions.data);
    if (page.totalPages > 0 && currentPage.value >= page.totalPages) {
      currentPage.value = page.totalPages - 1;
      return;
    }
    transactions.value = page.content;
    totalElements.value = page.totalElements;
    totalPages.value = page.totalPages;
	  } catch (e) {
	    if (requestId === requestSequence) {
	      loadError.value = getApiErrorMessage(e, 'Não foi possível carregar as transações.');
	    }
	  } finally {
	    if (requestId === requestSequence) loading.value = false;
	  }
}

function reloadFromFirstPage() {
  if (currentPage.value === 0) fetchTransactions();
  else currentPage.value = 0;
}

function switchPeriodMode(mode) {
  periodMode.value = mode;
  if (mode === 'range' && !startDate.value && !endDate.value) {
    const lastDay = new Date(selectedYear.value, selectedMonth.value, 0).getDate();
    startDate.value = `${selectedYear.value}-${String(selectedMonth.value).padStart(2, '0')}-01`;
    endDate.value = `${selectedYear.value}-${String(selectedMonth.value).padStart(2, '0')}-${String(lastDay).padStart(2, '0')}`;
  }
}

watch([selectedMonth, selectedYear, periodMode, pageSize, selectedSort], reloadFromFirstPage);

watch(currentPage, fetchTransactions);

watch([searchTerm, startDate, endDate, filters], () => {
  clearTimeout(reloadDebounce);
  reloadDebounce = setTimeout(reloadFromFirstPage, 350);
});

onBeforeUnmount(() => clearTimeout(reloadDebounce));

function openCreate() {
	  apiErrorMessage.value = '';
  isEditing.value = false;
  transactionForm.value = { ...initialForm };
  showFormModal.value = true;
}

function prepareEdit(t) {
  isEditing.value = true;
  const categoryId = categories.value.find(c => c.name === t.categoryName)?.id || '';
  transactionForm.value = { ...t, categoryId };
  showFormModal.value = true;
}

async function handleSave(payload) {
  apiErrorMessage.value = '';
  try {
    if (isEditing.value) {
      await api.put(`/transactions/${payload.id}`, payload);
    } else {
      await api.post('/transactions', payload);
    }
    showFormModal.value = false;
    fetchTransactions();
	  } catch (error) {
	    apiErrorMessage.value = getApiErrorMessage(error, 'Erro no servidor.');
	  }
}

function openDeleteConfirm(t) {
	  transactionToDelete.value = t;
	  if (t.groupId) showGroupDeleteModal.value = true;
	  else showConfirmModal.value = true;
}

async function confirmDelete(scope = 'single') {
	  if (!transactionToDelete.value) return;
	  try {
	    const base = `/transactions/${transactionToDelete.value.id}`;
	    const endpoint = scope === 'all' ? `${base}/group` : scope === 'forward' ? `${base}/group-forward` : base;
	    await api.delete(endpoint);
	    showConfirmModal.value = false;
	    showGroupDeleteModal.value = false;
	    transactionToDelete.value = null;
	    fetchTransactions();
	  } catch (e) {
	    loadError.value = getApiErrorMessage(e, 'Não foi possível excluir a transação.');
	  }
}

onMounted(async () => {
  await fetchCategories();
  await fetchTransactions();
});

</script>

<template>
  <div class="p-3 md:p-6 max-w-7xl mx-auto min-h-screen">

    <div class="flex flex-col md:flex-row justify-between items-start md:items-center gap-3 mb-4">
      <div class="w-full md:w-auto text-left">
        <h2 class="text-2xl md:text-3xl font-black text-slate-800 dark:text-slate-100 italic uppercase tracking-tighter leading-tight">
          Transações
        </h2>
        <p class="text-slate-500 dark:text-slate-400 text-[9px] font-black uppercase tracking-[0.2em]">
          {{ periodLabel }}
        </p>
      </div>

      <div class="flex flex-wrap items-center gap-2 w-full md:w-auto">
        <div v-if="!isMobile"
          class="flex items-center bg-white dark:bg-slate-800 px-2 py-0.5 rounded-lg border border-slate-100 dark:border-slate-700 shadow-sm h-8">
          <span class="text-[9px] font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wide mr-1.5">Ordenar</span>
          <select v-model="selectedSort"
            class="bg-transparent text-xs font-medium outline-none cursor-pointer text-blue-600 dark:text-blue-400 appearance-none w-24">
            <option v-for="opt in sortOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
          </select>
        </div>

        <div class="flex items-center gap-1.5 bg-white dark:bg-slate-800 px-1 py-0.5 rounded-lg shadow-sm border border-slate-100 dark:border-slate-700 h-8">
          <div role="group" aria-label="Tipo de período" class="flex items-center h-full rounded-md bg-slate-100 dark:bg-slate-700/60 p-0.5">
            <button v-for="mode in periodModes" :key="mode.value" type="button" :aria-pressed="periodMode === mode.value"
              @click="switchPeriodMode(mode.value)"
              class="h-full px-2 rounded text-[9px] font-black uppercase tracking-wide transition-all cursor-pointer"
              :class="periodMode === mode.value
                ? 'bg-white dark:bg-slate-600 shadow-sm text-blue-600 dark:text-blue-400'
                : 'text-slate-500 dark:text-slate-400 hover:text-slate-600 dark:hover:text-slate-300'">
              {{ mode.label }}
            </button>
          </div>
          <template v-if="periodMode === 'month'">
            <select v-model="selectedMonth" aria-label="Mês"
              class="bg-transparent text-xs font-medium outline-none w-16 text-center appearance-none cursor-pointer dark:text-slate-300">
              <option v-for="m in months" :key="m.value" :value="m.value">{{ m.label }}</option>
            </select>
            <div class="w-px h-4 bg-slate-200 dark:bg-slate-600"></div>
            <select v-model="selectedYear" aria-label="Ano"
              class="bg-transparent text-xs font-medium outline-none text-center appearance-none w-12 cursor-pointer dark:text-slate-300">
              <option v-for="y in years" :key="y" :value="y">{{ y }}</option>
            </select>
          </template>
        </div>

        <button @click="openCreate"
          class="bg-blue-600 dark:bg-blue-500 text-white px-4 py-1 rounded-lg font-semibold shadow-sm active:scale-95 transition-all text-xs uppercase flex items-center gap-1.5 h-9">
          <font-awesome-icon icon="plus" class="text-sm" />
          <span>Novo</span>
        </button>

      </div>
	    </div>

    <div v-if="periodMode === 'range'" class="mb-3 flex flex-wrap items-center gap-2">
      <label for="period-start-date" class="text-[9px] font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wide">De</label>
      <input id="period-start-date" v-model="startDate" type="date" :min="minDate" :max="endDate || maxDate"
        class="h-8 rounded-lg border border-slate-100 bg-white px-2 text-xs font-medium text-slate-700 outline-none cursor-pointer focus:ring-2 focus:ring-blue-500 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-300" />
      <label for="period-end-date" class="text-[9px] font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wide">Até</label>
      <input id="period-end-date" v-model="endDate" type="date" :min="startDate || minDate" :max="maxDate"
        class="h-8 rounded-lg border border-slate-100 bg-white px-2 text-xs font-medium text-slate-700 outline-none cursor-pointer focus:ring-2 focus:ring-blue-500 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-300" />
    </div>

    <div class="mb-3 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
      <div class="relative w-full sm:max-w-md">
        <font-awesome-icon icon="fa-solid fa-magnifying-glass" class="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[11px] text-slate-400 dark:text-slate-400" />
        <input
          v-model="searchTerm"
          type="search"
          maxlength="100"
          aria-label="Buscar transações"
          placeholder="Buscar por descrição ou categoria"
          class="h-9 w-full rounded-lg border border-slate-200 bg-white pl-9 pr-3 text-xs font-medium text-slate-700 outline-none transition-all placeholder:text-slate-500 focus:border-blue-400 focus:ring-2 focus:ring-blue-500/20 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:placeholder:text-slate-400"
        />
      </div>
      <div class="flex items-center justify-between gap-2 sm:justify-end">
        <button type="button" @click="showFilters = !showFilters" aria-label="Filtros" :aria-expanded="showFilters" aria-controls="transaction-filters"
          class="h-9 px-3 rounded-lg border shadow-sm flex items-center justify-center gap-1.5 text-[10px] font-semibold uppercase transition-all cursor-pointer active:scale-95"
          :class="showFilters || activeFilterCount
            ? 'border-blue-400 bg-blue-50 text-blue-600 dark:border-blue-600 dark:bg-blue-900/30 dark:text-blue-400'
            : 'border-slate-200 bg-white text-slate-600 hover:border-blue-400 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-300'">
          <font-awesome-icon icon="fa-solid fa-sliders" class="text-xs" />
          <span class="hidden sm:inline">Filtros</span>
          <span v-if="activeFilterCount" class="min-w-4 h-4 px-1 rounded-full bg-blue-600 dark:bg-blue-500 text-white text-[9px] font-black grid place-items-center">
            {{ activeFilterCount }}
          </span>
        </button>
        <span class="text-[10px] font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
          {{ totalElements }} {{ totalElements === 1 ? 'transação' : 'transações' }}
        </span>
      </div>
    </div>

    <TransactionFilters id="transaction-filters" v-model="filters" :categories="categories" :visible="showFilters"
      @clear="filters = emptyTransactionFilters()" />

	    <div v-if="loadError" role="alert" class="mb-4 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm font-semibold text-rose-600 dark:border-rose-800 dark:bg-rose-900/20 dark:text-rose-400">
	      {{ loadError }}
	    </div>

	    <div v-if="loading" class="py-16 text-center text-sm font-medium text-slate-500 dark:text-slate-400">
	      Carregando transações...
	    </div>
	    <div v-else-if="transactions.length === 0" class="rounded-2xl border border-dashed border-slate-200 py-16 text-center text-sm text-slate-400 dark:border-slate-700">
	      {{ emptyMessage }}
	    </div>
	    <div v-else>
      <TransactionTableDesktop v-if="!isMobile" :transactions="transactions" @edit="prepareEdit"
        @delete="openDeleteConfirm" />
      <TransactionCardsMobile v-else :transactions="transactions" @edit="prepareEdit" @delete="openDeleteConfirm" />
    </div>

    <PaginationControls
      v-if="!loading && totalElements > 0"
      v-model:current-page="currentPage"
      v-model:page-size="pageSize"
      :total-pages="totalPages"
      :total-elements="totalElements"
    />

    <TransactionModal :show="showFormModal" :editing="isEditing" :categories="categories" :initialData="transactionForm"
      :apiError="apiErrorMessage" @close="showFormModal = false" @save="handleSave" />

	    <ConfirmModal :show="showConfirmModal" title="Excluir Registro?"
      :message="`Deseja realmente excluir '${transactionToDelete?.description}'?`" confirmText="Sim, Excluir"
	      @close="showConfirmModal = false" @confirm="confirmDelete" />

	    <GroupDeleteModal :show="showGroupDeleteModal" :transaction="transactionToDelete"
	      @close="showGroupDeleteModal = false" @confirm="confirmDelete" />

  </div>
</template>
