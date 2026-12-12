#!/bin/sh
set -eu
message_file=$(mktemp)
trap 'rm -f "$message_file"' EXIT HUP INT TERM

check() {
    expected=$1
    printf '%s\n' "$2" > "$message_file"
    result=0
    git hook run commit-msg -- "$message_file" >/dev/null 2>&1 || result=$?
    if [ "$result" -ne "$expected" ]; then
        printf 'FAIL: expected %s, got %s: %s\n' "$expected" "$result" "$2" >&2
        exit 1
    fi
}

check 0 'feat(member): 회원 프로필 조회 추가'
check 0 'docs: 실행 방법 정리'
check 0 'fix(appointment): 중복 확정 방지

동시에 들어온 확정 요청을 일관되게 처리한다.

Refs: #123'
check 0 'chore(repo): Git 설정 정리

Refs: #2'
check 0 'build(backend): MySQL 의존성 추가

개발 환경의 DB 연결을 준비한다.'
check 1 'update'
check 1 'unknown(member): 변경'
check 1 'feat(Member): 변경'
check 1 'feat(member): '
check 1 'feat(member): 변경
빈 줄 없는 본문'
check 1 'feat(member): 변경

Refs: #이슈번호'
check 1 'feat(member): 변경

Refs: #1
마지막이 아닌 이슈 참조'
check 1 'feat(member): 변경

본문
Refs: #1'
check 1 '<type>(<scope>): <변경 내용>'
check 1 ''
printf 'PASS: commit-msg 정상 5개·거절 10개 검사\n'
