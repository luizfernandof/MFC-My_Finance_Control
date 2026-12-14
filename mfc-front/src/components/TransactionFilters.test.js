import { describe, expect, it } from 'vitest';
import { mount } from '@vue/test-utils';
import TransactionFilters from './TransactionFilters.vue';
import {buildTransactionParams, countActiveFilters, emptyTransactionFilters, formatPeriodLabel } from '../utils/transactionFilters';

const base = { page: 0, size: 10, sort: 'date,desc' };

describe('transactionFilters', () => {
  it('builds an empty filter with no active values', () => {
    const filters = emptyTransactionFilters();

    expect(Object.keys(filters)).toEqual(['type', 'categoryId', 'group', 'minAmount', 'maxAmount']);
    expect(countActiveFilters(filters)).toBe(0);
  });

  it('counts every filter that has a value', () => {
    expect(countActiveFilters({ ...emptyTransactionFilters(), type: 'EXPENSE', minAmount: ' 10,50 ', maxAmount: '  ' })).toBe(2);
    expect(countActiveFilters(undefined)).toBe(0);
  });

  it('sends only the month period when no filter is active', () => {
    expect(buildTransactionParams({ ...base, month: 3, year: 2026, search: '  mercado  ', filters: emptyTransactionFilters() }))
      .toEqual({ search: 'mercado', page: 0, size: 10, sort: 'date,desc', month: 3, year: 2026 });
  });

  it('replaces the month with the date range in range mode', () => {
    expect(buildTransactionParams({ ...base, periodMode: 'range', month: 3, year: 2026, startDate: '2026-01-15' }))
      .toEqual({ search: '', page: 0, size: 10, sort: 'date,desc', startDate: '2026-01-15' });

    expect(buildTransactionParams({ ...base, periodMode: 'range', startDate: '2026-01-15', endDate: '2026-02-28' }).endDate)
      .toBe('2026-02-28');
  });

  it('sends the active filters with normalized amounts', () => {
    const params = buildTransactionParams({
      ...base,
      month: 3,
      year: 2026,
      filters: { type: 'EXPENSE', categoryId: '4', group: 'RECURRING', minAmount: 'R$ 1.250,5', maxAmount: 'abc' }
    });

    expect(params).toMatchObject({ type: 'EXPENSE', categoryId: 4, group: 'RECURRING', minAmount: '1250.50' });
    expect(params).not.toHaveProperty('maxAmount');
  });

  it('describes the selected period', () => {
    expect(formatPeriodLabel('', '')).toBe('Todo o período');
    expect(formatPeriodLabel('2026-01-01', '')).toBe('A partir de 01/01/2026');
    expect(formatPeriodLabel('', '2026-02-28')).toBe('Até 28/02/2026');
    expect(formatPeriodLabel('2026-01-01', '2026-02-28')).toBe('01/01/2026 - 28/02/2026');
  });
});

describe('TransactionFilters', () => {
  const FontAwesomeStub = { template: '<span />' };
  const categories = [
    { id: 1, name: 'Alimentação', type: 'EXPENSE' },
    { id: 2, name: 'Salário', type: 'INCOME' }
  ];

  function mountFilters(props = {}) {
    return mount(TransactionFilters, {
      props: { visible: true, categories, modelValue: emptyTransactionFilters(), ...props },
      global: { stubs: { 'font-awesome-icon': FontAwesomeStub } }
    });
  }

  it('is hidden when it is not visible', () => {
    expect(mountFilters({ visible: false }).find('select').exists()).toBe(false);
  });

  it('emits the selected filters without mutating the prop', async () => {
    const modelValue = emptyTransactionFilters();
    const wrapper = mountFilters({ modelValue });

    await wrapper.get('#transaction-filter-group').setValue('INSTALLMENT');
    await wrapper.get('#transaction-filter-type').setValue('INCOME');

    expect(wrapper.emitted('update:modelValue')).toEqual([
      [{ ...emptyTransactionFilters(), group: 'INSTALLMENT' }],
      [{ ...emptyTransactionFilters(), type: 'INCOME' }]
    ]);
    expect(modelValue).toEqual(emptyTransactionFilters());
  });

  it('only lists categories of the selected type and drops an incompatible category', async () => {
    const wrapper = mountFilters({ modelValue: { ...emptyTransactionFilters(), type: 'INCOME' } });

    const options = wrapper.get('#transaction-filter-category').findAll('option');
    expect(options.map((option) => option.text())).toEqual(['Todas', 'Salário']);
    await wrapper.get('#transaction-filter-type').setValue('EXPENSE');
    expect(wrapper.emitted('update:modelValue')[0]).toEqual([{ ...emptyTransactionFilters(), type: 'EXPENSE', categoryId: '' }]);
  });

  it('keeps the category when the type still matches it', async () => {
    const wrapper = mountFilters({ modelValue: { ...emptyTransactionFilters(), categoryId: 2 } });

    await wrapper.get('#transaction-filter-type').setValue('INCOME');

    expect(wrapper.emitted('update:modelValue')[0]).toEqual([{ ...emptyTransactionFilters(), type: 'INCOME', categoryId: 2 }]);
  });

  it('shows the clear action only while a filter is active', async () => {
    const wrapper = mountFilters();
    expect(wrapper.find('[aria-label="Limpar filtros"]').exists()).toBe(false);

    await wrapper.setProps({ modelValue: { ...emptyTransactionFilters(), categoryId: 1 } });
    const clear = wrapper.get('[aria-label="Limpar filtros"]');
    await clear.trigger('click');

    expect(wrapper.emitted('clear')).toHaveLength(1);
  });
});
