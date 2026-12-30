#!/usr/bin/env node
// Small resvg batch adapter used by render_brand_icons.py.
const fs = require("node:fs");
const { Resvg } = require(process.env.LILT_RESVG_MODULE || "@resvg/resvg-js");

const jobs = JSON.parse(fs.readFileSync(process.argv[2], "utf8"));
for (const job of jobs) {
  const svg = fs.readFileSync(job.svg, "utf8");
  const renderer = new Resvg(svg, {
    fitTo: { mode: "original" },
    font: { loadSystemFonts: true },
  });
  const rendered = renderer.render();
  const expectedHeight = job.height || job.size;
  if (rendered.width !== job.size || rendered.height !== expectedHeight) {
    throw new Error(`${job.svg}: expected ${job.size}x${expectedHeight}px, got ${rendered.width}x${rendered.height}`);
  }
  fs.writeFileSync(job.png, rendered.asPng());
}
