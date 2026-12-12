import { build } from 'esbuild';
import { writeFileSync } from 'node:fs';
globalThis.window = {};
globalThis.document = {
  documentElement: {
    hasAttribute() {
      return false;
    },
  },
};
const { outputFiles } = await build({
  entryPoints: ['src/model.ts'],
  bundle: true,
  platform: 'node',
  format: 'esm',
  write: false,
});
const { demos, initial, demoBoards } = await import(
  'data:text/javascript;base64,' + Buffer.from(outputFiles[0].contents).toString('base64')
);
const { archive, position, follow, marks, messages, poll, tabs } = initial();
const now = Math.max(...Object.values(position).map((x) => x.t)) + 3600000;
for (const p of Object.values(position)) p.t -= now;
for (const m of messages) m.at -= now;
for (const m of marks) m.time -= now;
const seed = {
  demos,
  demoBoards,
  position,
  follow,
  marks,
  messages,
  tabs,
  list: poll.list,
  local: Object.fromEntries(Object.entries(archive).map(([k, t]) => [k, t.posts.length])),
};
writeFileSync(process.argv[2], JSON.stringify(seed));
