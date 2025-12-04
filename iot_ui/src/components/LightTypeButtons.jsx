// components/LightTypeButtons.jsx
import React from "react";

const LightTypeButtons = ({ lights, onLightSelect, currentView }) => {
    const getLightIcon = (type) => {
        const icons = {
            "living-room": "🛋️",
            bedroom: "🛏️",
            desk: "💡",
            hallway: "🚪",
            kitchen: "👨‍🍳",
            bathroom: "🚿",
        };
        return icons[type] || "💡";
    };

    return (
        <div className="space-y-2">
            <h3 className="text-sm font-medium text-gray-500 px-2 mb-2">
                ĐÈN CỦA BẠN
            </h3>
            {lights.map((light) => (
                <button
                    key={light.id}
                    onClick={() => onLightSelect(light)}
                    className={`w-full text-left p-3 rounded-lg flex items-center transition-colors ${
                        currentView === "light-control"
                            ? "bg-gray-100 hover:bg-gray-200"
                            : "hover:bg-gray-100"
                    }`}
                >
                    <span className="text-xl mr-3">
                        {getLightIcon(light.type)}
                    </span>
                    <div>
                        <div className="font-medium text-gray-800">
                            {light.name}
                        </div>
                        <div
                            className={`text-xs ${
                                light.isOn ? "text-green-500" : "text-gray-400"
                            }`}
                        >
                            {light.isOn ? "Đang bật" : "Đang tắt"}
                        </div>
                    </div>
                </button>
            ))}
        </div>
    );
};

export default LightTypeButtons;
