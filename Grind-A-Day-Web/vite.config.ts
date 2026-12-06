import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

// 프론트엔드는 백엔드와 완전히 별개인 정적 사이트다.
//  - 개발: npm run dev     → http://localhost:5173
//  - 배포: npm run build   → dist/ (아무 정적 호스팅에나 올림)
// 백엔드 주소는 VITE_API_BASE_URL 로 받는다 (.env.development / 배포 시 환경 변수).
// 프록시를 쓰지 않으므로 브라우저가 백엔드로 직접 요청한다 → 백엔드에 CORS 허용이 필요하다.
export default defineConfig(({ command, mode }) => {
  const env = loadEnv(mode, process.cwd());
  if (command === 'build' && mode === 'production' && !env.VITE_API_BASE_URL) {
    throw new Error('VITE_API_BASE_URL 이 없습니다. 예) VITE_API_BASE_URL=https://api.example.com npm run build');
  }
  return {
    plugins: [react()],
    base: '/',
    // host: true = 0.0.0.0 — 이 PC 밖(Tailscale·같은 공유기)에서도 접속 가능.
    // allowedHosts: IP 가 아닌 이름(MagicDNS *.ts.net)으로 들어오면 Vite 가 막으므로 허용해 둔다.
    server: { port: 5173, strictPort: true, host: true, allowedHosts: ['.ts.net'] },
    preview: { port: 4173, strictPort: true, host: true, allowedHosts: ['.ts.net'] },
  };
});
