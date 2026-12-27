import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const workflow = readFileSync(new URL('../workflows/publish.yml', import.meta.url), 'utf8').replace(/\r\n/g, '\n');
const verificationPush = "github.event_name == 'push' && github.ref == 'refs/heads/test/public-arc-consumption'";
const verificationCondition = '${{ ' + verificationPush + ' }}';
const otherPushCondition = '${{ !(' + verificationPush + ') }}';
const publicationCondition = '${{ github.event.deleted != true && !(' + verificationPush + ') && ' +
    "(github.event_name == 'workflow_dispatch' || github.ref_type != 'tag' || " +
    "(github.event.created == true && startsWith(github.ref_name, 'v'))) }}";

function job(text, name) {
    const part = new RegExp('^  ' + name + ':\\n(?:(?!^  [\\w-]+:).*(?:\\n|$))*', 'm').exec(text);
    assert.ok(part, 'Missing job ' + name);
    return part[0];
}

function step(text, name, condition, command) {
    assert.ok(text.includes(`      - name: ${name}\n        if: ${condition}\n        run: ${command}\n`),
        'Unexpected routing or command for ' + name);
}

function validateRouting(text) {
    const checks = job(text, 'detekt');
    const publish = job(text, 'publish');
    assert.match(checks, /github\.event\.deleted != true/);
    assert.match(checks, /java-version: '21'/);
    assert.doesNotMatch(checks, /secrets\.|packages:\s*write/);
    step(checks, 'Detekt', otherPushCondition, './gradlew detekt');
    step(checks, 'Check verification workflow routing', verificationCondition,
        'node --test .github/scripts/public-consumption-workflow.test.mjs');
    step(checks, 'Public Arc boundary checks', verificationCondition, './gradlew check verifyBoundaries --no-daemon --stacktrace');
    assert.ok(publish.includes(`    needs: detekt\n    if: ${publicationCondition}\n`));
    assert.match(publish, /^        run: \.\/gradlew publish /m);
}

test('verification pushes run the full no-publish check; other branch and release behavior remains explicit', () => {
    validateRouting(workflow);
});

test('the routing control fails if the exact no-publish guard is removed', () => {
    assert.throws(() => validateRouting(workflow.replace(' && !(' + verificationPush + ')', '')));
});

test('the routing control fails if check is weakened to Detekt or a different branch', () => {
    assert.throws(() => validateRouting(workflow.replace('check verifyBoundaries --no-daemon', 'detekt --no-daemon')));
    assert.throws(() => validateRouting(workflow.replaceAll('test/public-arc-consumption', 'test/another-branch')));
});
