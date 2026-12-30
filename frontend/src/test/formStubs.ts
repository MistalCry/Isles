export const formStubs = {
  'el-form': { template: '<form><slot /></form>' },
  'el-form-item': { props: ['label'], template: '<div :data-label="label"><slot /></div>' },
  'el-input-number': {
    props: ['modelValue', 'min', 'max', 'disabled'],
    emits: ['update:modelValue'],
    template: `
      <input type="number" :value="modelValue" :min="min" :max="max" :disabled="disabled"
        @input="$emit('update:modelValue', $event.target.valueAsNumber)" />
    `,
  },
}
