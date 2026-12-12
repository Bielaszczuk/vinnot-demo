import { spawnSync } from 'node:child_process';
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

import { applySecurityBackports, readBackportManifest, backportManifestHashes }
  from '../frontend-mobile/scripts/apply-security-backports.mjs';

const repositoryRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
// Projects whose high findings may pass only through their own reviewed backport manifest.
const backportProjects = Object.keys(backportManifestHashes);

const remediatedRoots = Object.freeze({
  braces: { source: 1240992, url: 'https://github.com/advisories/GHSA-vfj7-8cjw-p6xm', range: '<=3.0.3' },
});
// Reviewed, expiring exceptions for unpatched advisories (docs/en/infra/guides/dependency-security.md,
// "Findings and exceptions"). Each one names the advisory, the exact install paths and versions it
// covers per project, and an expiry date after which the gate blocks again. Nothing else is waived.
export const temporaryAdvisoryExceptions = Object.freeze([
  Object.freeze({
    issue: 564,
    owner: 'Bielaszczuk',
    expires: '2026-12-31',
    advisory: Object.freeze({ source: 1247710, url: 'https://github.com/advisories/GHSA-fc5q-39xc-vjpf',
      name: 'picomatch', range: '<=4.0.7' }),
    reason: 'No fixed picomatch release exists. It only runs in build and test tooling (Vite, Vitest, ESLint, '
      + 'Metro, Jest), is not shipped in the web bundle or the app, and only parses globs from repository configuration.',
    paths: Object.freeze({
      'frontend-react': Object.freeze({ 'node_modules/picomatch': '4.0.7' }),
      'frontend-mobile': Object.freeze({
        'node_modules/anymatch/node_modules/picomatch': '2.3.2',
        'node_modules/jest-util/node_modules/picomatch': '2.3.2',
        'node_modules/micromatch/node_modules/picomatch': '2.3.2',
        'node_modules/picomatch': '4.0.7',
        'node_modules/readdirp/node_modules/picomatch': '2.3.2',
      }),
      'docs-site': Object.freeze({ 'node_modules/picomatch': '2.3.2' }),
    }),
  }),
]);
const severities = ['info', 'low', 'moderate', 'high', 'critical'];
const blocking = severity => severity === 'high' || severity === 'critical';
const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);
const fail = message => { throw new Error(message); };

/** The reviewed exception for this high root, or undefined. A matching but expired exception, or one
 * whose install paths/versions differ from the reviewed ones, blocks instead of falling through. */
function exceptionFor({ name, via, entry, project, lock, now }) {
  const exception = temporaryAdvisoryExceptions.find(candidate => candidate.advisory.url === via.url);
  if (!exception) return undefined;
  const { advisory } = exception;
  if (via.name !== name || via.dependency !== name || name !== advisory.name || via.source !== advisory.source
    || via.severity !== 'high' || via.range !== advisory.range) fail('Unreviewed high/critical advisory');
  if (!(now.getTime() <= Date.parse(`${exception.expires}T23:59:59.999Z`))) {
    fail(`Temporary exception for ${advisory.url} expired on ${exception.expires} (issue #${exception.issue}); `
      + 'upgrade the package or renew the exception through review');
  }
  const paths = Object.hasOwn(exception.paths, project) ? exception.paths[project] : undefined;
  if (!paths || entry.severity !== 'high' || !entry.nodes.length || new Set(entry.nodes).size !== entry.nodes.length
    || entry.nodes.length !== Object.keys(paths).length
    || entry.nodes.some(path => !Object.hasOwn(paths, path) || lock.packages?.[path]?.version !== paths[path])) {
    fail('Unreviewed vulnerable package/version/path');
  }
  return exception;
}

/** Keep npm's complete report. Only verified, backported high roots and their exact propagated
 * packages, or roots covered by a reviewed unexpired temporary exception at their exact install
 * paths, may pass; malformed reports, unknown roots and scanner errors fail. */
export function evaluateNpmAudit({ report, auditStatus, project, lockContents,
  remediationProof, now = new Date() }) {
  if (!object(report) || report.auditReportVersion !== 2 || report.error
    || !object(report.vulnerabilities) || !object(report.metadata?.vulnerabilities)
    || ![0, 1].includes(auditStatus)) fail('Invalid or failed npm audit');
  const entries = Object.entries(report.vulnerabilities);
  for (const [name, entry] of entries) {
    if (!object(entry) || entry.name !== name || !severities.includes(entry.severity)
      || !Array.isArray(entry.via) || !Array.isArray(entry.nodes)) fail('Invalid vulnerability entry');
  }
  for (const severity of severities) {
    if (report.metadata.vulnerabilities[severity] !== entries.filter(([, v]) => v.severity === severity).length) {
      fail('Inconsistent npm vulnerability totals');
    }
  }
  if (report.metadata.vulnerabilities.total !== entries.length) fail('Inconsistent npm total');
  const blocked = entries.filter(([, v]) => blocking(v.severity));
  if ((blocked.length > 0) !== (auditStatus === 1)) fail('Audit status does not match high/critical findings');
  if (!blocked.length) return { exception: false, advisories: [] };
  const lock = JSON.parse(lockContents);
  const roots = new Set();
  const exceptedRoots = new Set();
  const excepted = new Map();
  function trace(name, visited = new Set()) {
    const entry = report.vulnerabilities[name];
    if (!entry) fail('Unknown advisory propagation');
    // npm propagation may be cyclic (Expo/Metro). Inspect each node once; an
    // isolated cycle still fails below because it has no remediated root.
    if (visited.has(name)) return;
    visited.add(name);
    for (const via of entry.via) {
      if (typeof via === 'string') trace(via, visited);
      else if (!object(via) || !severities.includes(via.severity)) fail('Invalid advisory');
      else if (blocking(via.severity)) {
        const exception = exceptionFor({ name, via, entry, project, lock, now });
        if (exception) { exceptedRoots.add(via.url); excepted.set(via.url, exception); continue; }
        const approved = remediatedRoots[name];
        if (!approved || via.name !== name || via.dependency !== name
          || via.source !== approved.source || via.url !== approved.url || via.severity !== 'high'
          || via.range !== approved.range) fail('Unreviewed high/critical advisory');
        roots.add(via.url);
      }
    }
  }
  const advisories = new Set();
  const backported = [];
  for (const [name, entry] of blocked) {
    roots.clear(); exceptedRoots.clear(); trace(name);
    if (!roots.size && !exceptedRoots.size) fail('High entry has no verified remediated advisory');
    if (entry.severity !== 'high') fail('Unreviewed vulnerable package/version/path');
    // An entry reached only through excepted roots is covered by the exception's pinned install paths.
    if (roots.size) backported.push([name, entry]);
    for (const root of roots) advisories.add(root);
  }
  const backportManifestHash = backportProjects.includes(project) ? backportManifestHashes[project] : undefined;
  if (backported.length) {
    if (!backportManifestHash || remediationProof?.manifestHash !== backportManifestHash) {
      fail('High/critical dependencies block: installed security backports are not verified');
    }
    const policy = readBackportManifest(resolve(repositoryRoot, project), project);
    for (const [name, entry] of backported) {
      const paths = policy.blockingPackages[name];
      if (!paths || !entry.nodes.length
        || new Set(entry.nodes).size !== entry.nodes.length
        || entry.nodes.length !== Object.keys(paths).length
        || entry.nodes.some(path => !paths[path] || lock.packages?.[path]?.version !== paths[path])) {
        fail('Unreviewed vulnerable package/version/path');
      }
    }
  }
  const result = { exception: excepted.size > 0, remediatedAdvisories: [...advisories].sort() };
  if (excepted.size) {
    result.temporaryExceptions = [...excepted.values()]
      .map(({ advisory, issue, expires }) => ({ advisory: advisory.url, issue, expires }))
      .sort((a, b) => a.advisory.localeCompare(b.advisory));
  }
  if (backported.length) result.backportManifestHash = backportManifestHash;
  return result;
}

export function auditProject(project, outputDirectory) {
  if (!['frontend-mobile', 'frontend-react', 'docs-site'].includes(project)) fail('Unknown npm project');
  const result = spawnSync('npm', ['audit', '--package-lock-only', '--include=dev', '--audit-level=high', '--json'],
    { cwd: project, encoding: 'utf8', maxBuffer: 16 * 1024 * 1024 });
  mkdirSync(outputDirectory, { recursive: true });
  // Save untouched stdout even when npm fails; error JSON must never be waived.
  writeFileSync(resolve(outputDirectory, `${project}.json`), result.stdout ?? '');
  if (result.error || result.signal) fail('npm audit process failed');
  const report = JSON.parse(result.stdout);
  const remediationProof = backportProjects.includes(project) && report.metadata?.vulnerabilities?.high > 0
    ? applySecurityBackports(resolve(project), true, project) : undefined;
  const evaluation = evaluateNpmAudit({ report, auditStatus: result.status, project,
    lockContents: readFileSync(`${project}/package-lock.json`), remediationProof });
  writeFileSync(resolve(outputDirectory, `${project}-decision.json`), JSON.stringify(evaluation, null, 2) + '\n');
  if (evaluation.remediatedAdvisories?.length) {
    console.log(`Verified installed security backports for ${evaluation.remediatedAdvisories.join(', ')}; raw npm findings retained.`);
  }
  for (const { advisory, issue, expires } of evaluation.temporaryExceptions ?? []) {
    console.log(`${project}: temporary exception for ${advisory} (issue #${issue}) until ${expires}; raw npm findings retained.`);
  }
  if (!evaluation.remediatedAdvisories?.length && !evaluation.temporaryExceptions?.length) {
    console.log(`${project}: no high/critical npm findings.`);
  }
  return evaluation;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try { auditProject(process.argv[2], process.argv[3]); }
  catch (error) { console.error(error.message); process.exitCode = 1; }
}
