import { writeFileSync } from 'node:fs';
import { TRIAGE_PLAYBOOK } from '../../../../server/src/triage/triagePrompt.ts';
writeFileSync(process.argv[2], TRIAGE_PLAYBOOK);
