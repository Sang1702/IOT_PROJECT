// components/LightControl.jsx
import React, { useState, useEffect } from "react";

const LightControl = ({ light, onLightUpdate }) => {
    const [brightness, setBrightness] = useState(light.brightness);

    useEffect(() => {
        setBrightness(light.brightness);
    }, [light.brightness]);


    const handleToggle = () => {
        onLightUpdate(light.id, { isOn: !light.isOn });
    };

    const handleBrightnessChange = (value) => {
        const newBrightness = Math.max(0, Math.min(100, value));
        setBrightness(newBrightness);
        onLightUpdate(light.id, { brightness: newBrightness });
    };

    const handleIncreaseBrightness = () => {
        const newBrightness = Math.min(100, brightness + 10);
        setBrightness(newBrightness);
        onLightUpdate(light.id, { brightness: newBrightness });
    };

    const handleDecreaseBrightness = () => {
        const newBrightness = Math.max(0, brightness - 10);
        setBrightness(newBrightness);
        onLightUpdate(light.id, { brightness: newBrightness });
    };


    return (
        <div>
            <div className="flex items-center mb-6">
                <span className="text-3xl mr-4">
                    {light.type === "living-room"
                        ? "🛋️"
                        : light.type === "bedroom"
                        ? "🛏️"
                        : light.type === "desk"
                        ? "💡"
                        : "🚪"}
                </span>
                <div>
                    <h1 className="text-2xl font-bold text-gray-800">
                        {light.name}
                    </h1>
                    <p
                        className={`text-sm ${
                            light.isOn ? "text-green-500" : "text-gray-500"
                        }`}
                    >
                        {light.isOn ? "Đang bật" : "Đang tắt"}
                    </p>
                </div>
            </div>

            <div className="bg-white rounded-lg shadow p-6 max-w-md">
                <div className="flex justify-center mb-8">
                    <div
                        className={`w-40 h-40 rounded-full flex items-center justify-center ${
                            light.isOn
                                ? `bg-yellow-100 ${
                                      brightness > 70
                                          ? "shadow-lg"
                                          : brightness > 40
                                          ? "shadow-md"
                                          : "shadow"
                                  }`
                                : "bg-gray-200"
                        }`}
                    >
                        <span className="text-5xl">
                            {light.isOn ? "💡" : "🔌"}
                        </span>
                    </div>
                </div>

                <div className="space-y-6">
                    <div className="flex space-x-4">
                        <button
                            onClick={handleToggle}
                            className={`flex-1 py-3 rounded-lg font-medium transition-colors ${
                                light.isOn
                                    ? "bg-red-500 hover:bg-red-600 text-white"
                                    : "bg-green-500 hover:bg-green-600 text-white"
                            }`}
                        >
                            {light.isOn ? "TẮT ĐÈN" : "BẬT ĐÈN"}
                        </button>
                    </div>

                    {light.isOn && (
                        <div className="space-y-4">
                            <div className="flex justify-between items-center">
                                <button
                                    onClick={handleDecreaseBrightness}
                                    className="w-12 h-12 bg-gray-200 rounded-full flex items-center justify-center hover:bg-gray-300 transition-colors"
                                    disabled={!light.isOn}
                                >
                                    <span className="text-xl">-</span>
                                </button>

                                <div className="flex-1 mx-4">
                                    <div className="flex justify-between mb-1">
                                        <span className="text-sm text-gray-500">
                                            Độ sáng
                                        </span>
                                        <span className="text-sm font-medium">
                                            {brightness}%
                                        </span>
                                    </div>
                                    <input
                                        type="range"
                                        min="0"
                                        max="100"
                                        value={brightness}
                                        onChange={(e) =>
                                            handleBrightnessChange(
                                                parseInt(e.target.value)
                                            )
                                        }
                                        className="w-full h-2 bg-gray-200 rounded-lg appearance-none cursor-pointer"
                                    />
                                </div>

                                <button
                                    onClick={handleIncreaseBrightness}
                                    className="w-12 h-12 bg-gray-200 rounded-full flex items-center justify-center hover:bg-gray-300 transition-colors"
                                    disabled={!light.isOn}
                                >
                                    <span className="text-xl">+</span>
                                </button>
                            </div>

                            <div className="grid grid-cols-4 gap-2">
                                {[25, 50, 75, 100].map((level) => (
                                    <button
                                        key={level}
                                        onClick={() =>
                                            handleBrightnessChange(level)
                                        }
                                        className={`py-2 rounded-lg ${
                                            brightness === level
                                                ? "bg-blue-500 text-white"
                                                : "bg-gray-200 hover:bg-gray-300"
                                        }`}
                                    >
                                        {level}%
                                    </button>
                                ))}
                            </div>
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
};

export default LightControl;
