import { test } from "@playwright/test";
import { register } from "../../../ha-docs/screenshots/capture.mjs";
import { rootfront } from "../../../ha-docs/screenshots/rootfront.mjs";

register(test, "rootfront", rootfront);
