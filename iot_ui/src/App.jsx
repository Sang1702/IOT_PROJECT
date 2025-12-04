// App.jsx
import React, { useState, useEffect } from "react";
import Sidebar from "./components/Sidebar";
import Dashboard from "./components/Dashboard";
import LightControl from "./components/LightControl";
import Chatbot from "./components/Chatbot";
import { updateLight, getList } from "./api/lightApi";

function App() {
    const [currentView, setCurrentView] = useState("dashboard");
    const [selectedLight, setSelectedLight] = useState(null);
    const [user, setUser] = useState({
        name: "Nguyễn Văn A",
        email: "nguyenvana@example.com",
        avatar: "/avatar.jpg",
    });

    const [lights, setLights] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(null);

    // Fetch danh sách đèn từ API khi component mount
    useEffect(() => {
        const fetchLights = async (showLoading = true) => {
            try {
                if (showLoading) setLoading(true);
                const data = await getList();
                const normalized = data.map(light => ({
                    ...light,
                    isOn: light.isOn !== undefined ? light.isOn : (light.on ?? false),
                }));
                setLights(normalized);
                setError(null);
            } catch (err) {
                console.error("Error fetching lights:", err);
                let errorMsg = "Không thể tải danh sách đèn. ";
                if (err.code === 'ERR_NETWORK' || err.message === 'Network Error') {
                    errorMsg += "Vui lòng kiểm tra backend có đang chạy không.";
                } else if (err.response?.status === 404) {
                    errorMsg += "Database chưa có đèn nào. Vui lòng tạo đèn trong database trước.";
                } else {
                    errorMsg += "Vui lòng thử lại sau.";
                }
                setError(errorMsg);
                setLights([]);
            } finally {
                if (showLoading) setLoading(false);
            }
        };

        // Lần đầu tải có loading
        fetchLights(true);

        // Poll nhẹ mỗi 3 giây để đồng bộ trạng thái nếu có thay đổi từ thiết bị IoT
        const intervalId = setInterval(async () => {
            try {
                const data = await getList();
                const normalized = data.map(light => ({
                    ...light,
                    isOn: light.isOn !== undefined ? light.isOn : (light.on ?? false),
                }));
                setLights(normalized);
                setSelectedLight(prev =>
                    prev ? normalized.find(l => l.id === prev.id) || prev : prev
                );
            } catch (e) {
                // chỉ log, không hiện popup để tránh làm phiền
                console.debug("Background refresh lights failed:", e.message);
            }
        }, 3000);

        return () => clearInterval(intervalId);
    }, []);

    const handleLightSelect = (light) => {
        setSelectedLight(light);
        setCurrentView("light-control");
    };

    const handleLightUpdate = (lightId, updates) => {
        // Tìm đèn hiện tại để lấy giá trị isOn nếu không được truyền
        const currentLight = lights.find(light => light.id === lightId);
        const isOn = updates.isOn !== undefined ? updates.isOn : (currentLight?.isOn ?? true);
        const brightness = updates.brightness !== undefined ? updates.brightness : (currentLight?.brightness ?? 100);

        updateLight(lightId, isOn, brightness)
            .then((updatedLight) => {
                const normalized = {
                    ...updatedLight,
                    isOn: updatedLight.isOn !== undefined
                        ? updatedLight.isOn
                        : (updatedLight.on ?? false),
                };

                setLights(
                    lights.map((light) =>
                        light.id === lightId ? normalized : light
                    )
                );
                // Cập nhật selectedLight nếu đang được chọn
                if (selectedLight && selectedLight.id === lightId) {
                    setSelectedLight(normalized);
                }
            })
            .catch(err => {
                console.error("Error updating light:", err);
                let errorMessage = "Có lỗi xảy ra khi cập nhật đèn";

                if (err.code === 'ERR_NETWORK' || err.message === 'Network Error') {
                    errorMessage = "Không thể kết nối đến server. Vui lòng kiểm tra backend có đang chạy không.";
                } else if (err.response?.status === 404) {
                    const errorData = err.response.data;
                    if (errorData?.error === "Light not found") {
                        errorMessage = `Không tìm thấy đèn với id ${lightId}. Vui lòng refresh trang để tải lại danh sách đèn.`;
                    } else {
                        errorMessage = `Lỗi 404: ${errorData?.message || err.response.statusText}`;
                    }
                } else if (err.response) {
                    errorMessage = err.response.data?.error || err.response.data?.message || `Lỗi ${err.response.status}: ${err.response.statusText}`;
                } else if (err.message) {
                    errorMessage = err.message;
                }

                alert("Lỗi: " + errorMessage);
            });
    };

    if (loading) {
        return (
            <div className="flex h-screen bg-gray-100 items-center justify-center">
                <div className="text-center">
                    <div className="text-xl text-gray-600">Đang tải...</div>
                </div>
            </div>
        );
    }

    return (
        <div className="flex h-screen bg-gray-100">
            <Sidebar
                user={user}
                lights={lights}
                onLightSelect={handleLightSelect}
                onDashboardClick={() => setCurrentView("dashboard")}
                currentView={currentView}
            />

            <main className="flex-1 overflow-auto p-6 relative">
                {error && (
                    <div className="mb-4 p-4 bg-yellow-100 border border-yellow-400 text-yellow-700 rounded">
                        {error}
                    </div>
                )}

                {currentView === "dashboard" && (
                    <Dashboard
                        lights={lights}
                        onLightSelect={handleLightSelect}
                    />
                )}

                {currentView === "light-control" && selectedLight && (
                    <LightControl
                        light={selectedLight}
                        onLightUpdate={handleLightUpdate}
                    />
                )}

                {/* Chatbot điều khiển đèn */}
                <Chatbot />
            </main>
        </div>
    );
}

export default App;
