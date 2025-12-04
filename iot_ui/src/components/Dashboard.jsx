// components/Dashboard.jsx
import React from "react";

const Dashboard = ({ lights, onLightSelect }) => {
    const totalLights = lights.length;
    const lightsOn = lights.filter((light) => light.isOn).length;

    return (
        <div>
            <h1 className="text-2xl font-bold text-gray-800 mb-6">Dashboard</h1>

            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6 mb-8">
                <div className="bg-white p-6 rounded-lg shadow">
                    <div className="flex items-center">
                        <div className="p-3 rounded-full bg-blue-100 text-blue-500 mr-4">
                            <span className="text-xl">💡</span>
                        </div>
                        <div>
                            <p className="text-sm text-gray-500">Tổng số đèn</p>
                            <p className="text-2xl font-bold">{totalLights}</p>
                        </div>
                    </div>
                </div>

                <div className="bg-white p-6 rounded-lg shadow">
                    <div className="flex items-center">
                        <div className="p-3 rounded-full bg-green-100 text-green-500 mr-4">
                            <span className="text-xl">🔆</span>
                        </div>
                        <div>
                            <p className="text-sm text-gray-500">
                                Đèn đang bật
                            </p>
                            <p className="text-2xl font-bold">{lightsOn}</p>
                        </div>
                    </div>
                </div>

                <div className="bg-white p-6 rounded-lg shadow">
                    <div className="flex items-center">
                        <div className="p-3 rounded-full bg-gray-100 text-gray-500 mr-4">
                            <span className="text-xl">🔌</span>
                        </div>
                        <div>
                            <p className="text-sm text-gray-500">
                                Đèn đang tắt
                            </p>
                            <p className="text-2xl font-bold">
                                {totalLights - lightsOn}
                            </p>
                        </div>
                    </div>
                </div>
            </div>

            <div className="bg-white rounded-lg shadow">
                <div className="p-4 border-b">
                    <h2 className="text-lg font-semibold">Đèn của bạn</h2>
                </div>
                <div className="divide-y">
                    {lights.map((light) => (
                        <div
                            key={light.id}
                            className="p-4 flex items-center justify-between"
                        >
                            <div className="flex items-center">
                                <span className="text-2xl mr-4">
                                    {light.type === "living-room"
                                        ? "🛋️"
                                        : light.type === "bedroom"
                                        ? "🛏️"
                                        : light.type === "desk"
                                        ? "💡"
                                        : "🚪"}
                                </span>
                                <div>
                                    <h3 className="font-medium">
                                        {light.name}
                                    </h3>
                                    <p
                                        className={`text-sm ${
                                            light.isOn
                                                ? "text-green-500"
                                                : "text-gray-500"
                                        }`}
                                    >
                                        {light.isOn
                                            ? `Đang bật - Độ sáng ${light.brightness}%`
                                            : "Đang tắt"}
                                    </p>
                                </div>
                            </div>
                            <button
                                onClick={() => onLightSelect(light)}
                                className="px-4 py-2 bg-blue-500 text-white rounded-lg hover:bg-blue-600 transition-colors"
                            >
                                Điều khiển
                            </button>
                        </div>
                    ))}
                </div>
            </div>
        </div>
    );
};

export default Dashboard;
