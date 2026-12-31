import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import AuthLayout from '@/layouts/AuthLayout.vue'

const ElDropdownStub = {
  name: 'ElDropdown',
  props: ['trigger', 'placement'],
  emits: ['command'],
  template: '<div class="el-dropdown-stub"><slot /><slot name="dropdown" /></div>',
}

function mountAuth() {
  return mount(AuthLayout, {
    slots: { default: '<form class="auth-form-stub" />' },
    global: {
      stubs: {
        ElDropdown: ElDropdownStub,
        ElDropdownMenu: { template: '<div><slot /></div>' },
        ElDropdownItem: {
          props: ['command'],
          template: '<button class="el-dropdown-item-stub" :data-command="command"><slot /></button>',
        },
        RouterLink: { props: ['to'], template: '<a href="#"><slot /></a>' },
      },
    },
  })
}

describe('AuthLayout split screen', () => {
  it('renders brand pitch, form slot, language and theme entries for guests', () => {
    const wrapper = mountAuth()
    expect(wrapper.find('.auth-layout__brand').exists()).toBe(true)
    expect(wrapper.find('.auth-layout__pitch h1').text().length).toBeGreaterThan(0)
    expect(wrapper.find('.auth-form-stub').exists()).toBe(true)
    expect(wrapper.find('.language-entry').exists()).toBe(true)
    expect(wrapper.find('.theme-toggle').exists()).toBe(true)
    const commands = wrapper.findAll('.el-dropdown-item-stub').map((item) => item.attributes('data-command'))
    expect(commands).toEqual(['zh-CN', 'en-US'])
    wrapper.unmount()
  })
})
