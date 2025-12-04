import React from "react";

const UserProfile = ({ user }) => {
    return (
        <div className="p-4 border-b">
            <div className="flex items-center space-x-3">
                <div className="w-12 h-12 bg-blue-500 rounded-full flex items-center justify-center text-white font-semibold">
                    {user.avatar ? (
                        <img
                            src={user.avatar}
                            alt="Avatar"
                            className="w-12 h-12 rounded-full"
                        />
                    ) : (
                        user.name.charAt(0)
                    )}
                </div>
                <div>
                    <h2 className="font-semibold text-gray-800">{user.name}</h2>
                    <p className="text-sm text-gray-500">{user.email}</p>
                </div>
            </div>
        </div>
    );
};

export default UserProfile;
