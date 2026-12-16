# AI 사용 기록

## 맡긴 작업
- #1 (2026-12-16) PRD 분석, 기초 구조 변경분을 작업 단위별 커밋으로 분리, 이슈·브랜치(dev, 작업 브랜치)·라벨 생성, PR 생성 및 병합
- #4 (2026-12-16) 공통 응답 모델(BaseEntity, BaseResponse, PageResponse, ErrorDetail, ResponseCodeAdvice)과 전역 예외 처리(ErrorCode, CustomException, GlobalExceptionHandler) 구현·테스트, 커밋·PR 생성
- #5 (2026-12-16) 사내·협력사 로그인 분리, JWT Access·Refresh 발급·재발급(rotation), 인증 필터·401/403 응답 구현·테스트, 커밋·PR 생성
- #5 (2026-12-17) PRD 범위 축소(P0만 유지, 결재 고정 규칙·상위 결재자 체인), `MSA_DESIGN.md` 작성(서비스·이벤트·내부 API·Gateway·JWT 규격), 백엔드 개발 가이드를 MSA 기준으로 수정, 작업 단위별 커밋
- #6 (2026-12-17) Gradle 멀티 모듈 전환(common-web, member·request·procurement-service), 공통 코드 common-web 분리, 인증 코드 member-service 이동, request·procurement 골격(yml·actuator·헬스체크 테스트), 서비스별 Dockerfile, CI 리포트 경로 수정, 작업 단위별 커밋

## 직접 한 작업
- #1 (2026-12-16) 백엔드 기초 설정 작성: `build.gradle` 의존성 정리, `application.yml`·`application-dev.yml`·`application-secret.yml.example`, `banner.txt`, `.gitignore`, `backend/infra/.gitignore`
- #1 (2026-12-16) 브랜치 전략 결정: 작업 브랜치 → `dev` → `main` 순서로 병합, `main` 병합 시 배포
- #5 (2026-12-17) 결재자 지정 규칙 결정: 상위 결재자 체인 (1단계 요청자의 상위 결재자, 2단계 그 상위 결재자)

## 수정 사례
- #5 (2026-12-17) 작업 계획에서 백엔드 개발 가이드의 단일 애플리케이션 기준 서술(인증 principal, 권한 계층 등)을 후속 이슈(#7·#11)로 미루려 했으나, 사용자가 반려하고 이번 작업에서 MSA 기준으로 고치도록 지시. 확인: `grep -n "AuthenticationPrincipal\|ADMIN > USER\|common/exception" backend/.claude/CLAUDE.md` → 결과 없음

## 프롬프트 변경

## 지침 파일
- #1 (2026-12-16) `.claude/CLAUDE.md`, `.claude/prds/PRD.md`, `.claude/skills/create-pr/SKILL.md`, `.claude/skills/sync-issue/SKILL.md`, `backend/.claude/CLAUDE.md` (first commit 에 포함)
- #5 (2026-12-16) `.claude/CLAUDE.md` 에 5장 코드 정렬 규칙 추가: PR 생성 전 `Ctrl+Alt+L`, `Ctrl+Alt+O` 실행
- #5 (2026-12-17) `.claude/prds/PRD.md` 범위 축소, `.claude/prds/MSA_DESIGN.md` 추가, `backend/.claude/CLAUDE.md` MSA 기준 수정·12장 추가. `.claude/prds/MSA_ARCHITECTURE_GUIDE.md` 는 추가했다가 사용자 결정으로 제거 (규격은 `MSA_DESIGN.md` 로 일원화)
