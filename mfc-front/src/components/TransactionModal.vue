<script setup>
import { ref, toRef, watch } from 'vue';
import BaseInput from './BaseInput.vue';
import { useEscapeClose } from '../composables/useEscapeClose';
import { parseCurrency } from '../utils/currency';

const props = defineProps({
  show: Boolean,
  editing: Boolean,
  categories: Array,
  initialData: Object,
  apiError: String
});

const emit = defineEmits(['close', 'save']);
useEscapeClose(toRef(props, 'show'), () => emit('close'));
const form = ref({ ...props.initialData });

watch(() => props.show, (isVisible) => {
  if (isVisible) {
    form.value = { ...props.initialData };
    if (form.value.categoryId) updateTypeFromCategory();
  }
});

function updateTypeFromCategory() {
  const category = props.categories.find(c => c.id === Number(form.value.categoryId));
  if (category) {
    form.value.type = category.type;
  }
}

watch(() => form.value.categoryId, updateTypeFromCategory);
watch(() => form.value.recurring, (val) => { if (val) form.value.installments = 1; });
watch(() => form.value.installments, (val) => { if (val > 1) form.value.recurring = false; });

const handleSubmit = () => {
  const payload = {
    ...form.value,
    amount: parseCurrency(form.value.amount),
    categoryId: Number(form.value.categoryId),
    installments: Number(form.value.installments) || 1,
    recurring: !!form.value.recurring,
    occurrences: form.value.recurring ? (Number(form.value.occurrences) || 12) : null
  };
  emit('save', payload);
};
</script>

<template>
	  <div v-if="show" role="dialog" aria-modal="true" aria-labelledby="transaction-modal-title" class="fixed inset-0 z-[100] flex items-end md:items-center justify-center p-0 md:p-4 bg-slate-900/60 backdrop-blur-sm">
    <div class="bg-white dark:bg-slate-800 rounded-t-[2rem] md:rounded-[2.5rem] shadow-2xl w-full max-w-lg p-6 md:p-10 border border-white dark:border-slate-700 max-h-[90vh] md:max-h-screen overflow-y-auto">
      
      <div class="flex justify-between items-center mb-6 md:mb-8">
	        <h2 id="transaction-modal-title" class="text-xl md:text-2xl font-black text-slate-800 dark:text-slate-100 italic tracking-tight">
          {{ editing ? 'Editar Registro' : 'Novo Lançamento' }}
        </h2>
        <button type="button" aria-label="Fechar lançamento" @click="$emit('close')" class="inline-flex min-h-11 min-w-11 items-center justify-center text-slate-500 hover:text-slate-700 dark:text-slate-400 dark:hover:text-slate-200 p-2">
          <font-awesome-icon icon="fa-solid fa-xmark" class="text-2xl" />
        </button>
      </div>

      <div v-if="apiError" class="mb-6 p-4 bg-rose-50 dark:bg-rose-900/20 text-rose-600 dark:text-rose-400 text-[10px] font-black rounded-2xl border border-rose-100 dark:border-rose-800 uppercase text-center tracking-widest">
        <i class="fa-solid fa-triangle-exclamation mr-2"></i>
        {{ apiError }}
      </div>

      <form @submit.prevent="handleSubmit" class="space-y-4 md:space-y-6">
	        <BaseInput label="O que é?" v-model="form.description" placeholder="Ex: Mensalidade Academia" required maxlength="200" />

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
	          <BaseInput label="Quanto? (R$)" v-model="form.amount" placeholder="0,00" inputmode="decimal" required />
	          <BaseInput label="Quando?" type="date" v-model="form.date" required />
        </div>

        <div>
          <label for="transaction-category" class="block text-[10px] font-black text-slate-500 dark:text-slate-400 uppercase tracking-widest mb-2 ml-1">Categoria</label>
          <div class="relative">
	            <select id="transaction-category" v-model="form.categoryId" @change="updateTypeFromCategory" required
              class="w-full px-4 py-3 bg-slate-50 dark:bg-slate-700 border border-slate-200 dark:border-slate-600 rounded-xl focus:ring-2 focus:ring-blue-500 outline-none transition-all font-medium text-slate-700 dark:text-slate-200 appearance-none">
              <option value="" disabled>Selecione uma categoria...</option>
              <option v-for="c in categories" :key="c.id" :value="c.id">
                {{ c.name }} ({{ c.type === 'INCOME' ? 'Receita' : 'Despesa' }})
              </option>
            </select>
            <font-awesome-icon icon="fa-solid fa-chevron-down" class="absolute right-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-400 pointer-events-none" />
          </div>
        </div>

        <div v-if="!editing" class="p-5 md:p-6 bg-slate-50 dark:bg-slate-700/50 rounded-[1.5rem] md:rounded-[2rem] border border-slate-100 dark:border-slate-600 space-y-4">
          <div v-if="form.type === 'EXPENSE'" class="flex items-center justify-between">
             <span class="text-[10px] font-black text-slate-500 dark:text-slate-400 uppercase">Parcelar em:</span>
	             <input type="number" v-model="form.installments" min="1" max="120" :disabled="form.recurring"
               class="w-16 md:w-20 p-2 bg-white dark:bg-slate-600 border border-slate-200 dark:border-slate-500 rounded-xl text-center font-bold outline-none focus:ring-2 focus:ring-blue-500 text-slate-700 dark:text-slate-200">
          </div>
          
          <div class="flex items-center justify-between pt-2 border-t border-slate-200/50 dark:border-slate-600">
            <label class="flex items-center gap-3 cursor-pointer">
              <input type="checkbox" v-model="form.recurring" :disabled="form.installments > 1" 
                class="w-5 h-5 rounded-lg text-blue-600 border-slate-300 dark:border-slate-500 focus:ring-blue-500">
              <span class="text-[10px] font-black text-slate-500 dark:text-slate-400 uppercase">Mensalidade Fixa</span>
            </label>
            <div v-if="form.recurring" class="flex items-center gap-2">
	               <input type="number" v-model="form.occurrences" min="2" max="120"
                 class="w-14 md:w-16 p-2 bg-white dark:bg-slate-600 border border-slate-200 dark:border-slate-500 rounded-xl text-center font-bold text-xs outline-none text-slate-700 dark:text-slate-200">
               <span class="text-[10px] font-bold text-slate-500 dark:text-slate-400 italic">meses</span>
            </div>
          </div>
        </div>

        <div class="flex flex-col md:flex-row gap-2 md:gap-4 pt-4">
          <button type="button" @click="$emit('close')" 
            class="order-2 md:order-1 flex-1 py-4 text-slate-500 dark:text-slate-400 font-black uppercase text-[10px] tracking-widest flex items-center justify-center gap-2 hover:bg-slate-50 dark:hover:bg-slate-700 rounded-2xl transition-all">
            Cancelar
          </button>
          <button type="submit" 
            class="order-1 md:order-2 flex-1 bg-blue-600 dark:bg-blue-500 text-white py-4 rounded-2xl font-black shadow-lg shadow-blue-200 dark:shadow-blue-900/30 hover:bg-blue-700 dark:hover:bg-blue-600 transition-all transform active:scale-95 uppercase text-[10px] tracking-widest flex items-center justify-center gap-2">
            <font-awesome-icon icon="fa-solid fa-check" />
            Confirmar Registro
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
