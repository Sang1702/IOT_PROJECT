// components/Chatbot.jsx
import React, { useState } from "react";
import axios from "axios";

const Chatbot = () => {
    const [messages, setMessages] = useState([
        {
            from: "bot",
            text: "Xin chào! Mình có thể giúp bạn bật/tắt đèn, chỉnh độ sáng hoặc hẹn giờ bật/tắt đèn.",
        },
    ]);
    const [input, setInput] = useState("");
    const [loading, setLoading] = useState(false);
    const [isOpen, setIsOpen] = useState(true);

    const sendMessage = async () => {
        const text = input.trim();
        if (!text) return;

        const userMsg = { from: "user", text };
        setMessages((prev) => [...prev, userMsg]);
        setInput("");
        setLoading(true);

        try {
            const resp = await axios.post("http://localhost:8080/api/v1/chat", {
                message: text,
            });

            const answer =
                resp.data?.answer ||
                "Mình chưa hiểu lắm yêu cầu của bạn, hãy thử diễn đạt lại nhé.";

            setMessages((prev) => [...prev, { from: "bot", text: answer }]);
        } catch (err) {
            console.error("Error calling chatbot API:", err);
            setMessages((prev) => [
                ...prev,
                {
                    from: "bot",
                    text: "Có lỗi khi gọi chatbot. Vui lòng kiểm tra backend hoặc kết nối mạng.",
                },
            ]);
        } finally {
            setLoading(false);
        }
    };

    const handleKeyDown = (e) => {
        if (e.key === "Enter" && !e.shiftKey) {
            e.preventDefault();
            sendMessage();
        }
    };

    if (!isOpen) {
        return (
            <button
                className="fixed bottom-4 right-4 bg-blue-600 hover:bg-blue-700 text-white rounded-full shadow-lg px-4 py-3 flex items-center space-x-2 text-sm"
                onClick={() => setIsOpen(true)}
            >
                <span className="text-lg">💡</span>
                <span>Chat đèn</span>
            </button>
        );
    }

    return (
        <div className="fixed bottom-4 right-4 w-96 max-w-[90vw] bg-white shadow-2xl rounded-2xl flex flex-col overflow-hidden border border-gray-200">
            <div className="bg-blue-600 text-white px-4 py-2 text-sm flex items-center justify-between">
                <div className="flex items-center space-x-2">
                    <span className="text-lg">💡</span>
                    <div className="flex flex-col leading-tight">
                        <span className="font-semibold">Chatbot điều khiển đèn</span>
                        <span className="text-[11px] text-blue-100">
                            Gõ lệnh bằng tiếng Việt để điều khiển đèn
                        </span>
                    </div>
                </div>
                <button
                    type="button"
                    onClick={() => setIsOpen(false)}
                    className="text-xs px-2 py-1 rounded-full bg-blue-500 hover:bg-blue-400"
                >
                    -
                </button>
            </div>

            <div className="flex-1 p-3 overflow-y-auto max-h-80 space-y-2 text-sm bg-gray-50">
                {messages.map((m, idx) => (
                    <div
                        key={idx}
                        className={`px-3 py-2 rounded-2xl whitespace-pre-wrap ${m.from === "user"
                            ? "bg-blue-500 text-white ml-auto max-w-[80%]"
                            : "bg-white text-gray-800 mr-auto max-w-[80%] border border-gray-200"
                            }`}
                    >
                        {m.text}
                    </div>
                ))}
                {loading && (
                    <div className="text-xs text-gray-400">Đang suy nghĩ...</div>
                )}
            </div>

            <div className="border-t bg-white px-3 py-2 flex items-center space-x-2">
                <textarea
                    className="flex-1 border rounded-md px-2 py-1 text-sm resize-none h-10 focus:outline-none focus:ring-1 focus:ring-blue-400"
                    placeholder="Ví dụ: bật đèn phòng ngủ 80%..."
                    value={input}
                    onChange={(e) => setInput(e.target.value)}
                    onKeyDown={handleKeyDown}
                />
                <button
                    onClick={sendMessage}
                    disabled={loading}
                    className="bg-blue-500 hover:bg-blue-600 disabled:bg-blue-300 text-white px-3 py-1 rounded-md text-sm"
                >
                    Gửi
                </button>
            </div>
        </div>
    );
};

export default Chatbot;


