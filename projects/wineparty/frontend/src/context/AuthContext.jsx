import { createContext, useContext, useEffect, useState } from "react";
import { getMe } from "../features/member/memberApi";
const AuthContext = createContext(null);
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [check, setCheck] = useState(!!localStorage.getItem("accessToken"));
  useEffect(() => {
    let active = true;
    const expire = () => { setUser(null); setCheck(false); };
    window.addEventListener("wineparty:auth-expired", expire);
    if (localStorage.getItem("accessToken")) {
      getMe().then((res) => { if (active) setUser(res.data); })
        .catch(() => { if (active) { localStorage.removeItem("accessToken"); localStorage.removeItem("refreshToken"); setUser(null); } })
        .finally(() => { if (active) setCheck(false); });
    }
    return () => { active = false; window.removeEventListener("wineparty:auth-expired", expire); };
  }, []);
  const login = (data) => {
    localStorage.setItem("accessToken", data.accessToken);
    localStorage.setItem("refreshToken", data.refreshToken);
    setUser({ memberId: data.memberId, memberName: data.memberName, role: data.role });
    setCheck(false);
  };
  const logout = () => { localStorage.removeItem("accessToken"); localStorage.removeItem("refreshToken"); setUser(null); setCheck(false); };
  return <AuthContext.Provider value={{ user, login, logout, check }}>{children}</AuthContext.Provider>;
}
// 수업처럼 Provider와 useAuth를 같은 파일에서 관리한다.
// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => useContext(AuthContext);
