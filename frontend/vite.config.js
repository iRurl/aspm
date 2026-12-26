import fs from 'node:fs';
import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { fileURLToPath, URL } from 'node:url';

export default defineConfig({
  plugins: [
    vue(),
    {
      name: 'emit-logo',
      generateBundle() {
        this.emitFile({ type: 'asset', fileName: 'logo.png', source: fs.readFileSync(new URL('./public/logo.png', import.meta.url)) });
      }
    }
  ],
  publicDir: false,
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
  },
  build: {
    outDir: 'dist',
    copyPublicDir: false,
    emptyOutDir: false,
    assetsDir: 'assets',
    chunkSizeWarningLimit: 2000
  },
  server: {
    port: 5173,
    proxy: { '/api': 'http://127.0.0.1:18080' }
  }
});
