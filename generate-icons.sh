#!/bin/bash
# 生成 PWA 所需的各种尺寸 PNG 图标
# 依赖: ImageMagick (magick/convert) 或 Inkscape 或 rsvg-convert

set -e

SVG_FILE="icon.svg"
SIZES=(72 96 128 144 152 192 384 512)

# 检查可用工具
if command -v magick &> /dev/null; then
    CONVERT_CMD="magick"
elif command -v convert &> /dev/null; then
    CONVERT_CMD="convert"
elif command -v inkscape &> /dev/null; then
    CONVERT_CMD="inkscape"
elif command -v rsvg-convert &> /dev/null; then
    CONVERT_CMD="rsvg-convert"
else
    echo "错误: 未找到图像转换工具"
    echo "请安装以下任一工具:"
    echo "  - ImageMagick: brew install imagemagick / apt install imagemagick"
    echo "  - Inkscape: brew install inkscape / apt install inkscape"
    echo "  - librsvg: brew install librsvg / apt install librsvg2-bin"
    exit 1
fi

echo "使用工具: $CONVERT_CMD"
echo "从 $SVG_FILE 生成 PNG 图标..."

for size in "${SIZES[@]}"; do
    OUTPUT="icon-${size}.png"
    echo "生成 ${size}x${size} -> $OUTPUT"

    case $CONVERT_CMD in
        magick|convert)
            $CONVERT_CMD -background none -resize ${size}x${size} "$SVG_FILE" "$OUTPUT"
            ;;
        inkscape)
            inkscape -w $size -h $size "$SVG_FILE" -o "$OUTPUT"
            ;;
        rsvg-convert)
            rsvg-convert -w $size -h $size "$SVG_FILE" -o "$OUTPUT"
            ;;
    esac
done

echo "完成！生成的图标："
ls -la icon-*.png

# 验证 manifest.json 中引用的图标是否存在
echo ""
echo "检查 manifest.json 引用的图标..."
for size in "${SIZES[@]}"; do
    if [ -f "icon-${size}.png" ]; then
        echo "✓ icon-${size}.png 存在"
    else
        echo "✗ icon-${size}.png 缺失"
    fi
done