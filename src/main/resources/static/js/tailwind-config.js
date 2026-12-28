tailwind.config = {
  theme: {
    extend: {
      colors: {
        'etiqa-yellow': '#FDB913',
        'etiqa-yellow-tint': '#FEF6DC',
        'on-etiqa-yellow': '#1F2937',
        'light-surface': '#F7F8FA',
        'light-surface-container-lowest': '#FFFFFF',
        'light-surface-container-low': '#F3F4F6',
        'light-surface-container': '#E5E7EB',
        'light-on-surface': '#111827',
        'light-on-surface-variant': '#6B7280',
        'light-primary': '#B45309',
        'light-on-primary': '#FFFFFF',
        'light-outline': '#9CA3AF',
        'light-error': '#B91C1C',
        'error-tint': '#FEF2F2',
        'success': '#059669',
        'success-dark': '#065F46',
        'success-tint': '#ECFDF5',
        'border-subtle': '#E5E7EB'
      },
      fontFamily: {
        headline: ['"Red Hat Text"', 'system-ui', 'sans-serif'],
        body: ['"Instrument Sans"', 'system-ui', 'sans-serif'],
        label: ['"Instrument Sans"', 'system-ui', 'sans-serif'],
        mono: ['"Spline Sans Mono"', 'monospace']
      },
      fontSize: {
        'display-md': ['2.25rem', { lineHeight: '2.75rem', fontWeight: '700' }],
        'headline-lg': ['1.875rem', { lineHeight: '2.25rem', fontWeight: '700' }],
        'headline-md': ['1.5rem', { lineHeight: '2rem', fontWeight: '700' }],
        'title-lg': ['1.125rem', { lineHeight: '1.625rem', fontWeight: '600' }],
        'title-md': ['1rem', { lineHeight: '1.5rem', fontWeight: '600' }],
        'body-lg': ['1rem', { lineHeight: '1.5rem', fontWeight: '400' }],
        'body-md': ['0.875rem', { lineHeight: '1.375rem', fontWeight: '400' }],
        'label-lg': ['0.875rem', { lineHeight: '1.25rem', fontWeight: '600' }],
        'label-sm': ['0.75rem', { lineHeight: '1rem', fontWeight: '600' }],
        'mono-md': ['0.875rem', { lineHeight: '1.25rem', fontWeight: '500' }]
      },
      spacing: {
        'gutter-xs': '0.25rem',
        'gutter-sm': '0.5rem',
        'gutter-md': '1rem',
        'gutter-lg': '1.5rem',
        'gutter-xl': '2rem',
        'card-pad': '2rem',
        'section': '2.5rem',
        'page-y': '3rem'
      },
      transitionDuration: {
        'state-change': '150ms',
        'card-hover': '200ms'
      }
    }
  }
};