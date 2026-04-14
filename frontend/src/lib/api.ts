const API_BASE = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8090";

export async function uploadDocument(file: File) {
  const formData = new FormData();
  formData.append("file", file);

  const res = await fetch(`${API_BASE}/api/documents`, {
    method: "POST",
    body: formData,
  });

  if (!res.ok) throw new Error("업로드 실패");
  return res.json();
}

export async function getDocuments() {
  const res = await fetch(`${API_BASE}/api/documents`);
  if (!res.ok) throw new Error("문서 목록 조회 실패");
  return res.json();
}

export async function deleteDocument(id: number) {
  const res = await fetch(`${API_BASE}/api/documents/${id}`, {
    method: "DELETE",
  });
  if (!res.ok) throw new Error("문서 삭제 실패");
}

export async function createSession(): Promise<{ sessionId: string }> {
  const res = await fetch(`${API_BASE}/api/chat/sessions`, {
    method: "POST",
  });
  if (!res.ok) throw new Error("세션 생성 실패");
  return res.json();
}

export async function getSessions() {
  const res = await fetch(`${API_BASE}/api/chat/sessions`);
  if (!res.ok) throw new Error("세션 목록 조회 실패");
  return res.json();
}

export async function getChatHistory(sessionId: string) {
  const res = await fetch(`${API_BASE}/api/chat/history/${sessionId}`);
  if (!res.ok) throw new Error("대화 이력 조회 실패");
  return res.json();
}

export function streamChat(
  question: string,
  sessionId: string | null,
  onSources: (sources: any) => void,
  onMessage: (content: string) => void,
  onDone: () => void,
  onError: (error: string) => void
) {
  const controller = new AbortController();

  fetch(`${API_BASE}/api/chat`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ question, sessionId }),
    signal: controller.signal,
  })
    .then((response) => {
      const reader = response.body?.getReader();
      const decoder = new TextDecoder();
      let buffer = "";

      function read() {
        reader?.read().then(({ done, value }) => {
          if (done) {
            onDone();
            return;
          }

          buffer += decoder.decode(value, { stream: true });
          const lines = buffer.split("\n");
          buffer = lines.pop() || "";

          for (const line of lines) {
            if (line.startsWith("event:")) {
              const eventType = line.substring(6).trim();
              continue;
            }
            if (line.startsWith("data:")) {
              const data = line.substring(5).trim();
              // Parse based on most recent event type
              if (buffer.includes("event:sources") || line.includes("sources")) {
                try {
                  const parsed = JSON.parse(data);
                  if (parsed.sources) {
                    onSources(parsed);
                  }
                } catch {}
              } else if (data === "") {
                onDone();
                return;
              } else {
                onMessage(data);
              }
            }
          }

          read();
        });
      }

      read();
    })
    .catch((err) => {
      if (err.name !== "AbortError") {
        onError(err.message);
      }
    });

  return controller;
}

export async function getStats() {
  const res = await fetch(`${API_BASE}/api/stats`);
  if (!res.ok) throw new Error("통계 조회 실패");
  return res.json();
}
