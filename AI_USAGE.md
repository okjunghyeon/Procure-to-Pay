# AI 사용 기록

## 맡긴 작업
- #1 (2026-12-16) PRD 분석, 기초 구조 변경분을 작업 단위별 커밋으로 분리, 이슈·브랜치(dev, 작업 브랜치)·라벨 생성, PR 생성 및 병합
- #4 (2026-12-16) 공통 응답 모델(BaseEntity, BaseResponse, PageResponse, ErrorDetail, ResponseCodeAdvice)과 전역 예외 처리(ErrorCode, CustomException, GlobalExceptionHandler) 구현·테스트, 커밋·PR 생성
- #5 (2026-12-16) 사내·협력사 로그인 분리, JWT Access·Refresh 발급·재발급(rotation), 인증 필터·401/403 응답 구현·테스트, 커밋·PR 생성

## 직접 한 작업
- #1 (2026-12-16) 백엔드 기초 설정 작성: `build.gradle` 의존성 정리, `application.yml`·`application-dev.yml`·`application-secret.yml.example`, `banner.txt`, `.gitignore`, `backend/infra/.gitignore`
- #1 (2026-12-16) 브랜치 전략 결정: 작업 브랜치 → `dev` → `main` 순서로 병합, `main` 병합 시 배포

## 수정 사례

## 프롬프트 변경

## 지침 파일
- #1 (2026-12-16) `.claude/CLAUDE.md`, `.claude/prds/PRD.md`, `.claude/skills/create-pr/SKILL.md`, `.claude/skills/sync-issue/SKILL.md`, `backend/.claude/CLAUDE.md` (first commit 에 포함)
- #5 (2026-12-16) `.claude/CLAUDE.md` 에 5장 코드 정렬 규칙 추가: PR 생성 전 `Ctrl+Alt+L`, `Ctrl+Alt+O` 실행
