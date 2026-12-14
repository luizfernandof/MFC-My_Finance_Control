import { parseCurrency } from './currency';

const FILTER_KEYS = ['type', 'categoryId', 'group', 'minAmount', 'maxAmount'];

export const periodModes = [
  { value: 'month', label: 'Mês' },
  { value: 'range', label: 'Período' }
];

export function emptyTransactionFilters() {
  return { type: '', categoryId: '', group: '', minAmount: '', maxAmount: '' };
}

export function countActiveFilters(filters) {
  return FILTER_KEYS.filter((key) => String(filters?.[key] ?? '').trim() !== '').length;
}

export function buildTransactionParams({
  periodMode = 'month',
  month,
  year,
  startDate = '',
  endDate = '',
  search = '',
  filters,
  page,
  size,
  sort
}) {
  const params = { search: search.trim(), page, size, sort };

  if (periodMode === 'range') {
    if (startDate) params.startDate = startDate;
    if (endDate) params.endDate = endDate;
  } else {
    params.month = month;
    params.year = year;
  }

  if (filters?.type) params.type = filters.type;
  const categoryId = Number(filters?.categoryId);
  if (categoryId > 0) params.categoryId = categoryId;
  if (filters?.group) params.group = filters.group;

  const minAmount = parseCurrency(filters?.minAmount);
  const maxAmount = parseCurrency(filters?.maxAmount);
  if (minAmount > 0) params.minAmount = minAmount.toFixed(2);
  if (maxAmount > 0) params.maxAmount = maxAmount.toFixed(2);

  return params;
}

export function formatPeriodLabel(startDate = '', endDate = '') {
  if (startDate && endDate) return `${formatIsoDate(startDate)} - ${formatIsoDate(endDate)}`;
  if (startDate) return `A partir de ${formatIsoDate(startDate)}`;
  if (endDate) return `Até ${formatIsoDate(endDate)}`;
  return 'Todo o período';
}

function formatIsoDate(isoDate) {
  const [year, month, day] = String(isoDate).split('-');
  return `${day}/${month}/${year}`;
}
