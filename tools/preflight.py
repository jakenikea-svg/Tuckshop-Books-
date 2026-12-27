#!/usr/bin/env python3
"""Pre-push checks for this repo's Kotlin tree.

Run before every push: `python3 tools/preflight.py`.

Three CI runs were lost to mistakes this catches in under a second:
  1. an import of a project symbol that does not exist (guessed rather than looked up)
  2. the same fun declared twice inside one class (an overload ambiguity, not a test)
  3. nothing here catches a *missing* import, so check the diff yourself for names a
     scripted move might have orphaned.
"""
import glob
import re
import sys

ROOTS = ['app/src/main/java', 'app/src/test/java']
RAW = re.compile(r'"""(?:.|\n)*?"""')
CLASS = re.compile(
    r'^(?:@\w+(?:\([^)]*\))?\s*)*'
    r'(?:(?:private|internal|public|open|abstract|sealed|data|value|enum|annotation|fun)\s+)*'
    r'(?:class|interface|object)\s+(\w+)', re.M)
FUN = re.compile(
    r'^(\s*)(?:(?:private|internal|public|protected|override|suspend|inline|operator|infix|'
    r'open|abstract)\s+)*fun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)\s*\(', re.M)
DECL = re.compile(
    r'^(?:@\w+(?:\([^)]*\))?\s*)*'
    r'(?:public |internal |private |open |abstract |sealed |data |value |inline |fun )*'
    r'(?:class|object|interface|typealias|val|var)\s+(\w+)|'
    r'^(?:public |internal |private |inline |suspend )*fun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)', re.M)


def blank_raw(text):
    return RAW.sub(lambda m: re.sub(r'[^\n]', ' ', m.group(0)), text)


def spans(text, pattern):
    out = []
    for match in pattern.finditer(text):
        start = text.find('{', match.end())
        if start < 0:
            continue
        depth = 0
        index = start
        while index < len(text):
            if text[index] == '{':
                depth += 1
            elif text[index] == '}':
                depth -= 1
                if depth == 0:
                    break
            index += 1
        out.append((match.start(), index))
    return out


def main():
    files = {f: open(f).read() for root in ROOTS for f in glob.glob(root + '/**/*.kt', recursive=True)}
    problems = []

    declarations = {}
    for path, text in files.items():
        package = re.search(r'^package\s+([\w.]+)', text, re.M)
        package = package.group(1) if package else ''
        for match in DECL.finditer(text):
            name = match.group(1) or match.group(2)
            declarations.setdefault(package + '.' + name, path)

    for path, text in files.items():
        for match in re.finditer(r'^import\s+(zw\.tuckshopbooks\.[\w.]+)', text, re.M):
            full = match.group(1)
            if full in declarations:
                continue
            parent = full.rsplit('.', 1)[0]
            if parent in declarations or any(k.startswith(full + '.') for k in declarations):
                continue
            if any(k.startswith(parent + '.') for k in declarations):
                continue
            problems.append(f'{path}: unresolved project import {full}')

    for path, text in files.items():
        clean = blank_raw(text)
        classes = spans(clean, CLASS)
        seen = {}
        for match in FUN.finditer(clean):
            owner = None
            for start, end in classes:
                if start < match.start() < end and (owner is None or start > owner[0]):
                    owner = (start, end)
            line = clean.count('\n', 0, match.start()) + 1
            seen.setdefault((owner, match.group(2)), []).append(line)
        for (_, name), lines in seen.items():
            if len(lines) > 1:
                problems.append(f'{path}: fun {name} declared {len(lines)}x (lines {lines})')

    if problems:
        print('preflight failed:')
        for problem in sorted(set(problems)):
            print('  ' + problem)
        return 1

    print(f'preflight ok: {len(files)} files')
    return 0


if __name__ == '__main__':
    sys.exit(main())
