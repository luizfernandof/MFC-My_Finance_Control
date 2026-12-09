import { mount } from '@vue/test-utils';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import ReportsModal from './ReportsModal.vue';
import api from '../services/api';

vi.mock('../services/api', () => ({
  default: {
    get: vi.fn()
  }
}));

const FontAwesomeStub = { template: '<span />' };

function mountModal(props = {}) {
  return mount(ReportsModal, {
    props: {
      show: true,
      reportType: 'transactions',
      ...props
    },
    global: {
      stubs: { 'font-awesome-icon': FontAwesomeStub }
    }
  });
}

describe('ReportsModal', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.URL.createObjectURL = vi.fn(() => 'blob:mock-url');
    window.URL.revokeObjectURL = vi.fn();
    HTMLAnchorElement.prototype.click = vi.fn();
  });

  it('renders income category report without horizon selector and calls incomes endpoint', async () => {
    api.get.mockResolvedValue({ data: new Uint8Array([37, 80, 68, 70]) });
    const wrapper = mountModal({ reportType: 'incomes' });

    expect(wrapper.text()).toContain('Receitas por Categoria');
    expect(wrapper.find('#report-horizon').exists()).toBe(false);

    await wrapper.find('#report-month').setValue(7);
    await wrapper.find('#report-year').setValue(2026);
    await wrapper.findAll('button').find(b => b.text().includes('Baixar PDF')).trigger('click');

    expect(api.get).toHaveBeenCalledWith('/reports/incomes/monthly', {
      params: { month: 7, year: 2026 },
      responseType: 'blob'
    });
  });

  it('renders horizon selector for commitments report and sends horizon param', async () => {
    api.get.mockResolvedValue({ data: new Uint8Array([37, 80, 68, 70]) });
    const wrapper = mountModal({ reportType: 'commitments' });

    expect(wrapper.text()).toContain('Compromissos Futuros');
    expect(wrapper.find('#report-horizon').exists()).toBe(true);

    await wrapper.find('#report-month').setValue(12);
    await wrapper.find('#report-year').setValue(2026);
    await wrapper.find('#report-horizon').setValue(12);
    await wrapper.findAll('button').find(b => b.text().includes('Baixar PDF')).trigger('click');

    expect(api.get).toHaveBeenCalledWith('/reports/commitments', {
      params: { month: 12, year: 2026, horizon: 12 },
      responseType: 'blob'
    });
  });
});
