// components/LogoutButton.jsx
import React from "react";

const LogoutButton = () => {
    const handleLogout = () => {
        // Xử lý đăng xuất ở đây
        console.log("Đăng xuất");
    };

    return (
        <div className="p-4 border-t">
            <button
                onClick={handleLogout}
                className="w-full flex items-center justify-center p-3 text-gray-700 rounded-lg border border-gray-300 hover:bg-gray-50 transition-colors"
            >
                <span className="mr-2">🚪</span>
                Đăng xuất
            </button>
        </div>
    );
};

export default LogoutButton;
