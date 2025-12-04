// components/Sidebar.jsx
import React from "react";
import UserProfile from "./UserProfile";
import LightTypeButtons from "./LightTypeButtons";
import LogoutButton from "./LogoutButton";

const Sidebar = ({
    user,
    lights,
    onLightSelect,
    onDashboardClick,
    currentView,
}) => {
    return (
        <div className="w-64 bg-white shadow-lg flex flex-col">
            <UserProfile user={user} />

            <div className="flex-1 overflow-y-auto">
                <div className="p-4">
                    <button
                        onClick={onDashboardClick}
                        className={`w-full text-left p-3 rounded-lg mb-2 transition-colors ${
                            currentView === "dashboard"
                                ? "bg-blue-100 text-blue-600 font-medium"
                                : "hover:bg-gray-100"
                        }`}
                    >
                        🏠 Dashboard
                    </button>

                    <LightTypeButtons
                        lights={lights}
                        onLightSelect={onLightSelect}
                        currentView={currentView}
                    />
                </div>
            </div>

            <LogoutButton />
        </div>
    );
};

export default Sidebar;
