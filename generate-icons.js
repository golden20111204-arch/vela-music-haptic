/**
 * PWA 图标生成脚本 (Node.js 纯实现)
 * 使用 canvas 在 Node.js 中将 SVG 渲染为多尺寸 PNG
 * 依赖: npm install canvas @xmldom/xmldom
 * 如果未安装，自动生成最小占位符 PNG
 * 
 * 用法: node generate-icons.js
 */

const fs = require('fs');
const path = require('path');

// 动态加载 canvas，失败则使用降级方案
let Canvas = null;
try {
    Canvas = require('canvas');
} catch (e) {
    console.log('未安装 canvas，将生成最小占位符 PNG');
}

const SIZES = [72, 96, 128, 144, 152, 192, 384, 512];
const OUTPUT_DIR = __dirname;

// 简单的图标绘制函数 - 使用 Canvas API 重绘我们的图标设计
function drawIcon(ctx, size) {
    const center = size / 2;
    const radius = size * 0.48;

    // 清空
    ctx.clearRect(0, 0, size, size);

    // 渐变背景
    const gradient = ctx.createLinearGradient(0, 0, size, size);
    gradient.addColorStop(0, '#00D4AA');
    gradient.addColorStop(1, '#00B894');

    // 发光效果（模拟）
    ctx.shadowColor = '#00D4AA';
    ctx.shadowBlur = size * 0.08;

    // 背景圆
    ctx.beginPath();
    ctx.arc(center, center, radius, 0, Math.PI * 2);
    ctx.fillStyle = gradient;
    ctx.fill();

    ctx.shadowBlur = 0;

    // 音符主干
    const noteX = center - size * 0.02;
    const noteTop = center - size * 0.25;
    const noteBottom = center + size * 0.15;

    ctx.beginPath();
    ctx.moveTo(noteX, noteTop);
    ctx.lineTo(noteX, noteBottom);
    ctx.strokeStyle = '#000';
    ctx.lineWidth = size * 0.05;
    ctx.lineCap = 'round';
    ctx.globalAlpha = 0.9;
    ctx.stroke();

    // 音符头 (椭圆)
    ctx.beginPath();
    ctx.ellipse(noteX, noteBottom - size * 0.02, size * 0.07, size * 0.05, -Math.PI / 9, 0, Math.PI * 2);
    ctx.fillStyle = '#000';
    ctx.fill();

    // 震动波纹
    ctx.globalAlpha = 0.6;
    ctx.lineWidth = size * 0.03;
    ctx.lineCap = 'round';
    ctx.strokeStyle = '#000';

    // 第一波
    ctx.beginPath();
    const wave1StartX = center + size * 0.15;
    const wave1StartY = center - size * 0.1;
    ctx.moveTo(wave1StartX, wave1StartY);
    ctx.quadraticCurveTo(
        center + size * 0.2, center - size * 0.05,
        wave1StartX, center
    );
    ctx.quadraticCurveTo(
        center + size * 0.2, center + size * 0.05,
        wave1StartX, center + size * 0.1
    );
    ctx.stroke();

    // 第二波
    ctx.globalAlpha = 0.4;
    ctx.lineWidth = size * 0.025;
    ctx.beginPath();
    const wave2StartX = center + size * 0.18;
    const wave2StartY = center - size * 0.15;
    ctx.moveTo(wave2StartX, wave2StartY);
    ctx.quadraticCurveTo(
        center + size * 0.25, center - size * 0.05,
        wave2StartX, center + size * 0.05
    );
    ctx.quadraticCurveTo(
        center + size * 0.25, center + size * 0.15,
        wave2StartX, center + size * 0.25
    );
    ctx.stroke();

    ctx.globalAlpha = 1.0;
}

// 生成最小有效的 1x1 透明 PNG (base64 解码)
const MINIMAL_PNG_BASE64 = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==';
const MINIMAL_PNG = Buffer.from(MINIMAL_PNG_BASE64, 'base64');

async function generateIcons() {
    console.log('开始生成 PWA 图标...\n');

    for (const size of SIZES) {
        const outputPath = path.join(OUTPUT_DIR, `icon-${size}.png`);

        try {
            if (Canvas) {
                // 使用 canvas 渲染高质量图标
                const canvas = Canvas.createCanvas(size, size);
                const ctx = canvas.getContext('2d');

                drawIcon(ctx, size);

                const buffer = canvas.toBuffer('image/png');
                fs.writeFileSync(outputPath, buffer);
                console.log(`✓ 生成 ${size}x${size} -> icon-${size}.png (Canvas 高质量)`);
            } else {
                // 降级：写入最小透明 PNG 占位符
                // 实际部署时请替换为真实图标
                fs.writeFileSync(outputPath, MINIMAL_PNG);
                console.log(`⚠ 生成占位符 ${size}x${size} -> icon-${size}.png (需替换为真实图标)`);
            }
        } catch (error) {
            console.error(`✗ 生成 ${size}x${size} 失败:`, error.message);
            // 兜底：写入占位符
            try {
                fs.writeFileSync(outputPath, MINIMAL_PNG);
            } catch (e) {}
        }
    }

    console.log('\n完成！');
    if (!Canvas) {
        console.log('提示: 如需高质量图标，请安装 canvas:');
        console.log('  npm install canvas @xmldom/xmldom');
        console.log('或使用在线工具从 icon.svg 生成:');
        console.log('  https://realfavicongenerator.net/');
        console.log('  https://www.pwabuilder.com/imageGenerator');
    }
}

// 检查依赖并运行
if (require.main === module) {
    generateIcons().catch(console.error);
}

module.exports = { generateIcons, drawIcon, SIZES };