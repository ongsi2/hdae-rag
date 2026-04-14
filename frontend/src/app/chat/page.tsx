"use client";

import { useState, useRef, useEffect } from "react";
import ReactMarkdown from "react-markdown";
import {
  streamChat,
  createSession,
  getSessions,
  getChatHistory,
} from "@/lib/api";
import {
  Send,
  Plus,
  MessageSquare,
  ChevronDown,
  ChevronRight,
  Loader2,
  FileText,
  Menu,
  X,
} from "lucide-react";

interface Message {
  role: "user" | "assistant";
  content: string;
  sources?: Source[];
}

interface Source {
  documentId: number;
  filename: string;
  chunkIndex: number;
  content: string;
}

interface Session {
  id: string;
  createdAt: string;
}

export default function ChatPage() {
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);
  const [sessionId, setSessionId] = useState<string | null>(null);
  const [sessions, setSessions] = useState<Session[]>([]);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [expandedSources, setExpandedSources] = useState<Set<number>>(
    new Set()
  );
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    loadSessions();
  }, []);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages]);

  async function loadSessions() {
    try {
      const data = await getSessions();
      setSessions(data);
    } catch {}
  }

  async function handleNewSession() {
    try {
      const { sessionId: newId } = await createSession();
      setSessionId(newId);
      setMessages([]);
      loadSessions();
    } catch {}
  }

  async function handleSelectSession(id: string) {
    setSessionId(id);
    setSidebarOpen(false);
    try {
      const history = await getChatHistory(id);
      setMessages(
        history.map((m: any) => ({ role: m.role, content: m.content }))
      );
    } catch {}
  }

  function toggleSource(index: number) {
    setExpandedSources((prev) => {
      const next = new Set(prev);
      if (next.has(index)) next.delete(index);
      else next.add(index);
      return next;
    });
  }

  async function handleSend() {
    if (!input.trim() || loading) return;

    const question = input.trim();
    setInput("");
    setLoading(true);

    const userMsg: Message = { role: "user", content: question };
    setMessages((prev) => [...prev, userMsg]);

    let assistantContent = "";
    let sources: Source[] = [];

    setMessages((prev) => [
      ...prev,
      { role: "assistant", content: "", sources: [] },
    ]);

    streamChat(
      question,
      sessionId,
      (data) => {
        if (data.sessionId && !sessionId) {
          setSessionId(data.sessionId);
          loadSessions();
        }
        sources = data.sources || [];
        setMessages((prev) => {
          const updated = [...prev];
          updated[updated.length - 1] = {
            role: "assistant",
            content: assistantContent,
            sources,
          };
          return updated;
        });
      },
      (content) => {
        assistantContent += content;
        setMessages((prev) => {
          const updated = [...prev];
          updated[updated.length - 1] = {
            role: "assistant",
            content: assistantContent,
            sources,
          };
          return updated;
        });
      },
      () => {
        setLoading(false);
        inputRef.current?.focus();
      },
      (error) => {
        setLoading(false);
        setMessages((prev) => {
          const updated = [...prev];
          updated[updated.length - 1] = {
            role: "assistant",
            content: "오류가 발생했습니다: " + error,
          };
          return updated;
        });
      }
    );
  }

  function handleKeyDown(e: React.KeyboardEvent) {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      handleSend();
    }
  }

  return (
    <div className="flex h-[calc(100vh-4rem)]">
      {/* Sidebar */}
      <aside
        className={`${
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        } lg:translate-x-0 fixed lg:static inset-y-16 left-0 z-40 w-72 bg-white border-r border-gray-200 transition-transform flex flex-col`}
      >
        <div className="p-4 border-b border-gray-200">
          <button
            onClick={handleNewSession}
            className="w-full flex items-center justify-center gap-2 px-4 py-2.5 bg-primary-600 text-white rounded-lg hover:bg-primary-700 transition text-sm font-medium"
          >
            <Plus size={16} /> 새 대화
          </button>
        </div>
        <div className="flex-1 overflow-y-auto p-2">
          {sessions.map((s) => (
            <button
              key={s.id}
              onClick={() => handleSelectSession(s.id)}
              className={`w-full text-left px-3 py-2.5 rounded-lg text-sm transition mb-1 flex items-center gap-2 ${
                sessionId === s.id
                  ? "bg-primary-50 text-primary-700"
                  : "text-gray-600 hover:bg-gray-100"
              }`}
            >
              <MessageSquare size={14} />
              <span className="truncate">
                {new Date(s.createdAt).toLocaleString("ko-KR")}
              </span>
            </button>
          ))}
        </div>
      </aside>

      {/* Overlay for mobile sidebar */}
      {sidebarOpen && (
        <div
          className="lg:hidden fixed inset-0 z-30 bg-black/20"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Chat Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Mobile header */}
        <div className="lg:hidden flex items-center gap-2 p-3 border-b border-gray-200 bg-white">
          <button onClick={() => setSidebarOpen(!sidebarOpen)}>
            {sidebarOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
          <span className="text-sm font-medium text-gray-700">대화 목록</span>
        </div>

        {/* Messages */}
        <div className="flex-1 overflow-y-auto px-4 py-6">
          {messages.length === 0 ? (
            <div className="flex flex-col items-center justify-center h-full text-center">
              <div className="w-16 h-16 bg-primary-100 rounded-2xl flex items-center justify-center mb-4">
                <MessageSquare className="w-8 h-8 text-primary-600" />
              </div>
              <h2 className="text-xl font-semibold text-gray-900 mb-2">
                문서에 대해 질문하세요
              </h2>
              <p className="text-gray-500 max-w-md">
                업로드된 PDF 문서를 기반으로 AI가 답변합니다. 질문을 입력하면
                관련 문서를 검색하여 정확한 답변을 생성합니다.
              </p>
            </div>
          ) : (
            <div className="max-w-3xl mx-auto space-y-6">
              {messages.map((msg, i) => (
                <div key={i}>
                  <div
                    className={`flex ${
                      msg.role === "user" ? "justify-end" : "justify-start"
                    }`}
                  >
                    <div
                      className={`max-w-[80%] ${
                        msg.role === "user"
                          ? "chat-bubble-user"
                          : "chat-bubble-assistant"
                      }`}
                    >
                      {msg.role === "assistant" ? (
                        <div className="prose prose-sm max-w-none">
                          <ReactMarkdown>{msg.content || "..."}</ReactMarkdown>
                        </div>
                      ) : (
                        <p className="whitespace-pre-wrap">{msg.content}</p>
                      )}
                    </div>
                  </div>

                  {/* Sources */}
                  {msg.sources && msg.sources.length > 0 && (
                    <div className="mt-2 ml-0">
                      <button
                        onClick={() => toggleSource(i)}
                        className="flex items-center gap-1 text-xs text-gray-500 hover:text-gray-700 transition"
                      >
                        {expandedSources.has(i) ? (
                          <ChevronDown size={14} />
                        ) : (
                          <ChevronRight size={14} />
                        )}
                        참조 문서 ({msg.sources.length}개)
                      </button>
                      {expandedSources.has(i) && (
                        <div className="mt-2 space-y-2">
                          {msg.sources.map((src, j) => (
                            <div
                              key={j}
                              className="p-3 bg-gray-50 border border-gray-200 rounded-lg text-xs"
                            >
                              <div className="flex items-center gap-1 text-gray-600 mb-1">
                                <FileText size={12} />
                                <span className="font-medium">
                                  {src.filename}
                                </span>
                                <span className="text-gray-400">
                                  (청크 #{src.chunkIndex})
                                </span>
                              </div>
                              <p className="text-gray-700 line-clamp-3">
                                {src.content}
                              </p>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              ))}

              {loading && (
                <div className="flex items-center gap-2 text-gray-400 text-sm">
                  <Loader2 className="w-4 h-4 animate-spin" />
                  답변 생성 중...
                </div>
              )}
              <div ref={messagesEndRef} />
            </div>
          )}
        </div>

        {/* Input */}
        <div className="border-t border-gray-200 bg-white p-4">
          <div className="max-w-3xl mx-auto flex gap-3">
            <textarea
              ref={inputRef}
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              placeholder="질문을 입력하세요..."
              rows={1}
              className="flex-1 resize-none rounded-xl border border-gray-300 px-4 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-primary-500 focus:border-transparent"
            />
            <button
              onClick={handleSend}
              disabled={!input.trim() || loading}
              className="px-4 py-3 bg-primary-600 text-white rounded-xl hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed transition"
            >
              <Send size={18} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
