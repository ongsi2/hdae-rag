# RAG 문서 질의응답 서비스

PDF 문서를 업로드하면 내용을 벡터화하고, 사용자가 자연어로 질문하면 관련 문서 청크를 검색(RAG)하여 AI가 답변하는 서비스입니다.

## 아키텍처

```
┌─────────────┐     ┌──────────────────────────────────────────┐
│  Next.js 15  │────▶│         Spring Boot 3.x (Java 17)        │
│  Frontend    │◀────│                                          │
│  :4100       │ SSE │  ┌─────────┐  ┌───────────┐  ┌────────┐ │
└─────────────┘     │  │Document │  │Embedding  │  │ Chat   │ │
                    │  │Service  │  │Service    │  │Service │ │
                    │  └────┬────┘  └─────┬─────┘  └───┬────┘ │
                    │       │             │            │       │
                    └───────┼─────────────┼────────────┼───────┘
                            │             │            │
              ┌─────────────┼─────────────┼────────────┘
              │             │             │
     ┌────────▼───┐  ┌─────▼─────┐  ┌────▼─────┐
     │ PostgreSQL  │  │   Redis   │  │ OpenAI   │
     │ + pgvector  │  │  Cache    │  │   API    │
     │   :5432     │  │  :6379    │  │          │
     └─────────────┘  └───────────┘  └──────────┘
```

## 기술 스택

| 구분 | 기술 |
|------|------|
| Backend | Spring Boot 3.3, Java 17, Spring Data JPA, WebFlux |
| Vector DB | PostgreSQL 16 + pgvector (cosine similarity) |
| Cache | Redis 7 (임베딩 캐싱, 응답 캐싱) |
| AI | OpenAI text-embedding-3-small, GPT-4o-mini |
| Frontend | Next.js 15, React 19, TypeScript, Tailwind CSS |
| API 문서 | SpringDoc OpenAPI (Swagger UI) |
| Infra | Docker Compose, Kubernetes |
| 모니터링 | Spring Actuator, Micrometer, Prometheus |

## 주요 기능

### RAG 파이프라인
1. **문서 업로드**: PDF 파일 업로드 → PDFBox로 텍스트 추출
2. **청크 분할**: 500토큰 단위로 분할 (50토큰 오버랩)
3. **벡터화**: OpenAI text-embedding-3-small로 임베딩 생성 (비동기 처리)
4. **검색**: pgvector cosine similarity로 상위 5개 유사 청크 검색
5. **답변 생성**: GPT-4o-mini로 컨텍스트 기반 답변 (SSE 스트리밍)

### 성능 최적화
- **비동기 임베딩**: `@Async` + `CompletableFuture`로 병렬 처리
- **임베딩 캐싱**: Redis에 동일 텍스트 임베딩 캐싱 (24시간 TTL)
- **응답 캐싱**: 자주 묻는 질문+답변 Redis 캐싱 (1시간 TTL)
- **SSE 스트리밍**: 답변을 실시간 토큰 단위로 전송

### API 엔드포인트

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/documents` | PDF 문서 업로드 |
| GET | `/api/documents` | 문서 목록 조회 |
| GET | `/api/documents/{id}` | 문서 상세 조회 |
| DELETE | `/api/documents/{id}` | 문서 삭제 |
| POST | `/api/chat` | 질문 (SSE 스트리밍) |
| POST | `/api/chat/sessions` | 새 채팅 세션 |
| GET | `/api/chat/sessions` | 세션 목록 |
| GET | `/api/chat/history/{sessionId}` | 대화 이력 |
| GET | `/api/stats` | 서비스 통계 |

## 빠른 시작 (Docker Compose)

### 사전 요구사항
- Docker & Docker Compose
- OpenAI API Key

### 실행

```bash
# 1. 환경변수 설정
cp .env.example .env
# .env 파일에 OPENAI_API_KEY 입력

# 2. 전체 서비스 실행
docker-compose up -d

# 3. 접속
# Frontend: http://localhost:4100
# Backend API: http://localhost:8090
# Swagger UI: http://localhost:8090/swagger-ui.html
```

## Kubernetes 배포 (Minikube)

### 사전 요구사항
- minikube
- kubectl
- Docker

### 실행

```bash
# 1. Minikube 시작
minikube start --driver=docker

# 2. Minikube Docker 환경 사용
eval $(minikube docker-env)

# 3. 이미지 빌드
docker build -t rag-backend:latest ./backend
docker build -t rag-frontend:latest ./frontend

# 4. Ingress 활성화
minikube addons enable ingress

# 5. K8s 리소스 배포
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/postgres.yaml
kubectl apply -f k8s/redis.yaml
kubectl apply -f k8s/backend.yaml
kubectl apply -f k8s/frontend.yaml
kubectl apply -f k8s/ingress.yaml

# 6. Secret 수정 (실제 API Key)
kubectl edit secret rag-secrets -n rag-service

# 7. hosts 파일에 추가
echo "$(minikube ip) rag.local" | sudo tee -a /etc/hosts

# 8. 접속
# http://rag.local
```

### 상태 확인

```bash
kubectl get pods -n rag-service
kubectl logs -f deployment/backend -n rag-service
```

## 프로젝트 구조

```
.
├── backend/                      # Spring Boot 백엔드
│   ├── src/main/java/com/autoever/rag/
│   │   ├── config/               # 설정 (Async, Redis, OpenAI, CORS, Swagger)
│   │   ├── controller/           # REST 컨트롤러
│   │   ├── service/              # 비즈니스 로직
│   │   ├── repository/           # JPA 리포지토리 (pgvector 네이티브 쿼리)
│   │   ├── model/                # JPA 엔티티
│   │   └── dto/                  # 요청/응답 DTO
│   ├── src/main/resources/
│   │   ├── application.yml       # 설정 파일
│   │   └── schema.sql            # DB 스키마 (pgvector)
│   ├── build.gradle
│   └── Dockerfile
├── frontend/                     # Next.js 프론트엔드
│   ├── src/
│   │   ├── app/                  # App Router 페이지
│   │   │   ├── page.tsx          # 메인 (문서 업로드)
│   │   │   ├── chat/page.tsx     # 채팅 UI
│   │   │   └── dashboard/page.tsx # 대시보드
│   │   └── lib/api.ts            # API 클라이언트
│   ├── package.json
│   └── Dockerfile
├── k8s/                          # Kubernetes 매니페스트
│   ├── namespace.yaml
│   ├── configmap.yaml
│   ├── secret.yaml
│   ├── postgres.yaml             # PVC + Deployment + Service
│   ├── redis.yaml
│   ├── backend.yaml
│   ├── frontend.yaml
│   └── ingress.yaml
├── docker-compose.yml
└── .env.example
```
