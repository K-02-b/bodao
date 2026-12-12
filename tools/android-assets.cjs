// Optional regeneration of static native icons. Built PNGs are included in the project.
const sharp = require('sharp'),
  React = require('react'),
  lucide = require('lucide-react');
const { renderToStaticMarkup } = require('react-dom/server');
const icons = [
  'Compass',
  'Radio',
  'Plus',
  'Archive',
  'UserRound',
  'Search',
  'Bell',
  'Star',
  'Download',
  'MessageCircle',
  'ArrowLeft',
  'ChevronRight',
  'ChevronLeft',
  'ChevronDown',
  'Ellipsis',
  'Check',
  'FileDown',
  'Settings',
  'BellPlus',
  'BellRing',
  'Cookie',
  'Clipboard',
  'QrCode',
  'KeyRound',
  'Mail',
  'AlarmClock',
  'Trash2',
  'Pencil',
  'BookOpen',
  'RefreshCw',
  'Bookmark',
  'Reply',
  'Moon',
  'Sun',
  'Share2',
  'FolderInput',
  'CloudDownload',
  'WifiOff',
  'X',
  'Info',
  'LayoutGrid',
  'SlidersHorizontal',
  'SquareStack',
  'Tags',
  'Pause',
  'ShieldCheck',
  'History',
  'CircleCheck',
  'ExternalLink',
  'Globe',
  'Copy',
  'Smartphone',
  'PlusCircle',
  'SquarePen',
  'Send',
  'EyeOff',
  'ArrowUpRight',
  'BookMarked',
  'LockKeyhole',
];
const dst = 'android/res/drawable-nodpi/';
(async () => {
  for (const name of icons) {
    if (!lucide[name]) throw Error(name);
    const svg = renderToStaticMarkup(
      React.createElement(lucide[name], { size: 80, color: '#151515', strokeWidth: 1.85 }),
    );
    await sharp(Buffer.from(svg))
      .resize(80, 80)
      .png()
      .toFile(dst + 'ic_' + name.toLowerCase() + '.png');
  }
  await sharp('public/media/cape.svg', { density: 180 })
    .resize(960, 350)
    .png()
    .toFile(dst + 'cape.png');
  console.log('Android icons ready');
})();
