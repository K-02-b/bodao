const sharp = require('sharp');
(async () => {
  for (const size of [192, 512])
    await sharp('public/icon.svg', { density: 300 })
      .resize(size, size)
      .png()
      .toFile('public/icon-' + size + '.png');
})();
