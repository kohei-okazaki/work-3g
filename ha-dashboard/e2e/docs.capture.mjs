import { test } from '@playwright/test'
import { register } from '../../ha-docs/screenshots/capture.mjs'
import { dashboard } from '../../ha-docs/screenshots/dashboard.mjs'

register(test, 'dashboard', dashboard)
