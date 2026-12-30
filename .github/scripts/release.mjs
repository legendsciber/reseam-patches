import { execFileSync } from 'node:child_process';
import { appendFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';

const run = (command, args) =>
	execFileSync(command, args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();

const setOutput = (key, value) => {
	const file = process.env.GITHUB_OUTPUT;
	if (file) appendFileSync(file, `${key}=${value}\n`);
	else console.log(`${key}=${value}`);
};

const repo = process.env.GITHUB_REPOSITORY || '';
const commitUrl = (hash) => (repo ? ` ([${hash.slice(0, 7)}](https://github.com/${repo}/commit/${hash}))` : ` (${hash.slice(0, 7)})`);

const tags = run('git', ['tag', '--list', 'v*'])
	.split('\n')
	.map((tag) => {
		const match = tag.match(/^v(\d+)\.(\d+)\.(\d+)$/);
		return match
			? { tag, major: Number(match[1]), minor: Number(match[2]), patch: Number(match[3]) }
			: null;
	})
	.filter(Boolean)
	.sort((a, b) => b.major - a.major || b.minor - a.minor || b.patch - a.patch);

const latest = tags[0];
const range = latest ? `${latest.tag}..HEAD` : 'HEAD';
const raw = run('git', ['log', '--no-merges', '--pretty=format:%H%x1f%s%x1f%b%x1e', range]);
const commits = raw
	.split('\x1e')
	.map((record) => record.trim())
	.filter(Boolean)
	.map((record) => {
		const [hash, subject, body = ''] = record.split('\x1f');
		const match = subject.match(/^([a-zA-Z]+)(?:\(([^)]+)\))?(!)?:\s*(.+)$/);
		return {
			hash,
			subject,
			body,
			type: match ? match[1].toLowerCase() : 'other',
			scope: match?.[2] ?? null,
			breaking: Boolean(match?.[3]) || /BREAKING CHANGE/i.test(body),
			description: match?.[4] ?? subject,
		};
	});

if (commits.length === 0) {
	console.log('No commits since the last release; nothing to publish.');
	setOutput('release', 'false');
	process.exit(0);
}

let major = latest?.major ?? 0;
let minor = latest?.minor ?? 0;
let patch = latest?.patch ?? 0;
let bump;
if (!latest) {
	bump = commits.some((commit) => commit.breaking) ? 'major' : 'minor';
} else if (commits.some((commit) => commit.breaking)) {
	bump = 'major';
} else if (commits.some((commit) => commit.type === 'feat')) {
	bump = 'minor';
} else {
	bump = 'patch';
}

if (bump === 'major') {
	major += 1;
	minor = 0;
	patch = 0;
} else if (bump === 'minor') {
	minor += 1;
	patch = 0;
} else {
	patch += 1;
}

const version = `${major}.${minor}.${patch}`;
const tag = `v${version}`;
const date = new Date().toISOString().slice(0, 10);
const compareUrl = repo && latest ? `https://github.com/${repo}/compare/${latest.tag}...${tag}` : '';
const heading = repo
	? `## [${version}](${compareUrl || `https://github.com/${repo}/releases/tag/${tag}`}) (${date})`
	: `## ${version} (${date})`;

const bullet = (commit) =>
	`* ${commit.scope ? `**${commit.scope}:** ` : ''}${commit.description}${commitUrl(commit.hash)}`;

const sections = [
	{ types: ['feat'], title: '### ✨ New Features' },
	{ types: ['fix'], title: '### 🐛 Bug Fixes' },
	{ types: ['bump'], title: '### 🚀 Updated App Support' },
	{ types: ['perf'], title: '### 🔧 Improvements' },
];

const body = [heading, ''];
const breaking = commits.filter((commit) => commit.breaking);
if (breaking.length > 0) {
	body.push('### ⚠️ Breaking Changes', '', ...breaking.map(bullet), '');
}
const categorized = new Set();
for (const section of sections) {
	const group = commits.filter((commit) => section.types.includes(commit.type));
	group.forEach((commit) => categorized.add(commit));
	if (group.length > 0) body.push(section.title, '', ...group.map(bullet), '');
}
const remaining = commits.filter((commit) => !categorized.has(commit));
if (remaining.length > 0) {
	body.push('### 📝 Other Changes', '', ...remaining.map(bullet), '');
}

const notes = `${body.join('\n').trim()}\n`;
mkdirSync('build', { recursive: true });
writeFileSync('build/notes.md', notes);

const changelogPath = 'CHANGELOG.md';
let changelog = existsSync(changelogPath) ? readFileSync(changelogPath, 'utf8') : '# Changelog\n\n';
if (!changelog.startsWith('# Changelog')) changelog = `# Changelog\n\n${changelog}`;
const firstNewline = changelog.indexOf('\n');
const rest = (firstNewline >= 0 ? changelog.slice(firstNewline + 1) : '').replace(/^\n+/, '');
writeFileSync(changelogPath, `# Changelog\n\n${notes}\n${rest}`.trimEnd() + '\n');

setOutput('release', 'true');
setOutput('tag', tag);
setOutput('version', version);
setOutput('bump', bump);
console.log(`Releasing ${tag} (${bump}) with ${commits.length} commit(s).`);
