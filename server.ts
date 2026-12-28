import cookieParser from 'cookie-parser';
import crypto from 'crypto';
import {once} from 'events';
import express from 'express';
import fs from 'fs';
import http from 'http';
import path from 'path';
import {fileURLToPath} from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

type CharacterId = 'card_kid' | 'fouji' | 'kano' | 'felix' | 'byte' | 'squawk' | 'hoot';
type CharacterMood = 'idle' | 'happy' | 'think' | 'shock';

const VALID_AVATARS: CharacterId[] = ['card_kid', 'fouji', 'kano', 'felix', 'byte', 'squawk', 'hoot'];
const VALID_MOODS: CharacterMood[] = ['idle', 'happy', 'think', 'shock'];

interface RoomPlayer {
  id: string;
  name: string;
  avatarId: CharacterId;
  mood: CharacterMood;
  isHost: boolean;
  isBot: boolean;
  ready: boolean;
}

interface RoomMessage {
  id: string;
  sender: string;
  text: string;
  timestamp: number;
}

type ServerGameMode =
  | 'solitaire'
  | 'callbreak'
  | 'spades'
  | 'hearts'
  | 'crazy8s'
  | 'blackjack'
  | 'kachuful'
  | 'mindi'
  | 'teendopaanch'
  | 'courtpiece'
  | 'twentynine'
  | 'teenpatti'
  | 'rummy'
  | 'sattepesatta'
  | 'bhabhi'
  | 'bluff'
  | 'andarbahar'
  | 'spider'
  | 'freecell'
  | 'pyramid'
  | 'holdem'
  | 'baccarat'
  | 'videopoker'
  | 'ginrummy'
  | 'president'
  | 'euchre'
  | 'donkey'
  | 'speed'
  | 'war'
  | 'slapjack'
  | 'uno'
  | 'tripeaks'
  | 'gofish'
  | 'oldmaid'
  | 'snap'
  | 'thirtyone'
  | 'golf'
  | 'memory'
  | 'highlow'
  | 'spoons'
  | 'saataath'
  | 'twentyeight'
  | 'fiftysix'
  | 'hazari'
  | 'gulamchor'
  | 'marriage21'
  | 'mangatha'
  | 'chokdi'
  | 'chataay'
  | 'kaaliteeri'
  | 'seep'
  | 'sevenupdown'
  | 'palace'
  | 'bigtwo'
  | 'yaniv'
  | 'cribbage'
  | 'contractrummy'
  | 'canasta'
  | 'bidwhist'
  | 'minibridge'
  | 'threecardpoker'
  | 'omaha'
  | 'thoso';

interface WifiRoom {
  code: string;
  hostName: string;
  gameMode: ServerGameMode;
  maxPlayers: number;
  status: 'waiting' | 'playing';
  players: RoomPlayer[];
  messages: RoomMessage[];
  sharedState: unknown | null;
  updatedAt: number;
}

interface LeaderboardRecord {
  id: string;
  name: string;
  elo: number;
  wins: number;
  matches: number;
  favoriteGame: ServerGameMode;
  region: string;
}

const rooms = new Map<string, WifiRoom>();

const globalChat: RoomMessage[] = [
  {
    id: 'msg-1',
    sender: 'Elena V.',
    text: 'Anyone up for a 4-player Kachuful or Mindi table on local Wi-Fi?',
    timestamp: Date.now() - 1000 * 60 * 14,
  },
  {
    id: 'msg-2',
    sender: 'Marcus Chen',
    text: 'Grandmaster bot just trapped my 10 of Hearts on Mindi trick 11. Brutal.',
    timestamp: Date.now() - 1000 * 60 * 6,
  },
];

const leaderboard: LeaderboardRecord[] = [
  {id: 'lb-1', name: 'Prof. Hoot', elo: 1845, wins: 142, matches: 198, favoriteGame: 'kachuful', region: 'IN'},
  {id: 'lb-2', name: 'Capt. Squawk', elo: 1790, wins: 118, matches: 171, favoriteGame: 'mindi', region: 'IN'},
  {id: 'lb-3', name: 'Kenji Takahashi', elo: 1732, wins: 96, matches: 145, favoriteGame: 'callbreak', region: 'JP'},
  {id: 'lb-4', name: 'Amara Okafor', elo: 1688, wins: 84, matches: 130, favoriteGame: 'teenpatti', region: 'NG'},
  {id: 'lb-5', name: 'Byte', elo: 1640, wins: 77, matches: 124, favoriteGame: 'rummy', region: 'US'},
  {id: 'lb-6', name: 'Felix', elo: 1595, wins: 65, matches: 109, favoriteGame: 'solitaire', region: 'FR'},
];

const VALID_MODES: ServerGameMode[] = [
  'solitaire',
  'callbreak',
  'spades',
  'hearts',
  'crazy8s',
  'blackjack',
  'kachuful',
  'mindi',
  'teendopaanch',
  'courtpiece',
  'twentynine',
  'teenpatti',
  'rummy',
  'sattepesatta',
  'bhabhi',
  'bluff',
  'andarbahar',
  'spider',
  'freecell',
  'pyramid',
  'holdem',
  'baccarat',
  'videopoker',
  'ginrummy',
  'president',
  'euchre',
  'donkey',
  'speed',
  'war',
  'slapjack',
  'uno',
  'tripeaks',
  'gofish',
  'oldmaid',
  'snap',
  'thirtyone',
  'golf',
  'memory',
  'highlow',
  'spoons',
  'saataath',
  'twentyeight',
  'fiftysix',
  'hazari',
  'gulamchor',
  'marriage21',
  'mangatha',
  'chokdi',
  'chataay',
  'kaaliteeri',
  'seep',
  'sevenupdown',
  'palace',
  'bigtwo',
  'yaniv',
  'cribbage',
  'contractrummy',
  'canasta',
  'bidwhist',
  'minibridge',
  'threecardpoker',
  'omaha',
  'thoso',
];

async function startServer() {
  const app = express();
  app.set('trust proxy', 1);
  app.use(express.json({limit: '1mb'}));
  app.use(cookieParser());

  app.get('/api/health', (_req, res) => {
    res.json({ok: true});
  });

  // List active discoverable local Wi-Fi rooms
  app.get('/api/rooms', (_req, res) => {
    const cutoff = Date.now() - 1000 * 60 * 60;
    const active: WifiRoom[] = [];
    for (const [code, room] of rooms.entries()) {
      if (room.updatedAt < cutoff) {
        rooms.delete(code);
      } else {
        active.push(room);
      }
    }
    res.json({rooms: active});
  });

  // Host a new Wi-Fi room
  app.post('/api/rooms', (req, res) => {
    const {hostName, playerId, avatarId, gameMode, maxPlayers} = req.body ?? {};
    const safeName = String(hostName || 'Player 01').slice(0, 24);
    const safeAvatar: CharacterId = VALID_AVATARS.includes(avatarId) ? avatarId : 'card_kid';
    const safeMode = VALID_MODES.includes(gameMode) ? gameMode : 'spades';
    const safeMax = Math.min(8, Math.max(2, Number(maxPlayers) || 4));
    const code = `WIFI-${Math.floor(1000 + Math.random() * 9000)}`;

    const room: WifiRoom = {
      code,
      hostName: safeName,
      gameMode: safeMode,
      maxPlayers: safeMax,
      status: 'waiting',
      players: [
        {
          id: String(playerId || 'host-1'),
          name: safeName,
          avatarId: safeAvatar,
          mood: 'idle',
          isHost: true,
          isBot: false,
          ready: true,
        },
      ],
      messages: [
        {
          id: `sys-${Date.now()}`,
          sender: 'Table Host',
          text: `${safeName} opened ${code} for ${safeMode.toUpperCase()}.`,
          timestamp: Date.now(),
        },
      ],
      sharedState: null,
      updatedAt: Date.now(),
    };
    rooms.set(code, room);
    res.status(201).json({room});
  });

  // Get single room state
  app.get('/api/rooms/:code', (req, res) => {
    const code = String(req.params.code || '').toUpperCase().trim();
    const room = rooms.get(code);
    if (!room) {
      res.status(404).json({error: 'Room not found on local network.'});
      return;
    }
    res.json({room});
  });

  // Join existing Wi-Fi room
  app.post('/api/rooms/:code/join', (req, res) => {
    const code = String(req.params.code || '').toUpperCase().trim();
    const room = rooms.get(code);
    if (!room) {
      res.status(404).json({error: 'No active table matches that Wi-Fi code.'});
      return;
    }
    const {playerId, playerName, avatarId} = req.body ?? {};
    const pid = String(playerId || `guest-${Date.now()}`);
    const pname = String(playerName || 'Guest').slice(0, 24);
    const pavatar: CharacterId = VALID_AVATARS.includes(avatarId) ? avatarId : 'felix';

    const existing = room.players.find((p) => p.id === pid);
    if (!existing) {
      if (room.players.length >= room.maxPlayers) {
        res.status(409).json({error: 'Table is already full.'});
        return;
      }
      room.players.push({
        id: pid,
        name: pname,
        avatarId: pavatar,
        mood: 'idle',
        isHost: false,
        isBot: false,
        ready: true,
      });
      room.messages.push({
        id: `join-${Date.now()}`,
        sender: 'Table Host',
        text: `${pname} joined over local Wi-Fi.`,
        timestamp: Date.now(),
      });
    } else {
      existing.name = pname;
      existing.avatarId = pavatar;
    }
    room.updatedAt = Date.now();
    res.json({room});
  });

  // Sync a player's public expression mood (never reveals hidden hand data)
  app.post('/api/rooms/:code/mood', (req, res) => {
    const code = String(req.params.code || '').toUpperCase().trim();
    const room = rooms.get(code);
    if (!room) {
      res.status(404).json({error: 'Room not found.'});
      return;
    }
    const {playerId, mood} = req.body ?? {};
    const target = room.players.find((p) => p.id === String(playerId || ''));
    if (target && VALID_MOODS.includes(mood)) {
      target.mood = mood;
      room.updatedAt = Date.now();
    }
    res.json({room});
  });

  // Start match or sync shared game state
  app.post('/api/rooms/:code/sync', (req, res) => {
    const code = String(req.params.code || '').toUpperCase().trim();
    const room = rooms.get(code);
    if (!room) {
      res.status(404).json({error: 'Room not found.'});
      return;
    }
    const {status, sharedState, fillBots} = req.body ?? {};
    if (fillBots) {
      const botPresets: {name: string; avatarId: CharacterId}[] = [
        {name: 'Felix (Bot)', avatarId: 'felix'},
        {name: 'Byte (Bot)', avatarId: 'byte'},
        {name: 'Capt. Squawk (Bot)', avatarId: 'squawk'},
        {name: 'Prof. Hoot (Bot)', avatarId: 'hoot'},
        {name: 'Card Kid (Bot)', avatarId: 'card_kid'},
        {name: 'Maya (Bot)', avatarId: 'felix'},
        {name: 'Rohan (Bot)', avatarId: 'byte'},
      ];
      let idx = 0;
      while (room.players.length < room.maxPlayers && idx < botPresets.length) {
        const preset = botPresets[idx];
        room.players.push({
          id: `bot-${idx + 1}`,
          name: preset.name,
          avatarId: preset.avatarId,
          mood: 'idle',
          isHost: false,
          isBot: true,
          ready: true,
        });
        idx++;
      }
    }
    if (status === 'playing' || status === 'waiting') {
      room.status = status;
    }
    if (sharedState !== undefined) {
      room.sharedState = sharedState;
    }
    room.updatedAt = Date.now();
    res.json({room});
  });

  // Room chat
  app.post('/api/rooms/:code/chat', (req, res) => {
    const code = String(req.params.code || '').toUpperCase().trim();
    const room = rooms.get(code);
    if (!room) {
      res.status(404).json({error: 'Room not found.'});
      return;
    }
    const {sender, text} = req.body ?? {};
    const cleanText = String(text || '').trim().slice(0, 240);
    if (!cleanText) {
      res.status(400).json({error: 'Empty message.'});
      return;
    }
    const msg: RoomMessage = {
      id: `rm-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      sender: String(sender || 'Player').slice(0, 24),
      text: cleanText,
      timestamp: Date.now(),
    };
    room.messages = [...room.messages.slice(-49), msg];
    room.updatedAt = Date.now();
    res.json({room});
  });

  // Global leaderboard
  app.get('/api/leaderboard', (_req, res) => {
    const sorted = [...leaderboard].sort((a, b) => b.elo - a.elo);
    res.json({entries: sorted});
  });

  app.post('/api/leaderboard', (req, res) => {
    const {id, name, elo, wins, matches, favoriteGame} = req.body ?? {};
    const safeId = String(id || '').trim();
    const safeName = String(name || 'Club Player').slice(0, 24);
    if (!safeId) {
      res.status(400).json({error: 'Missing player id.'});
      return;
    }
    const existingIdx = leaderboard.findIndex((e) => e.id === safeId);
    const record: LeaderboardRecord = {
      id: safeId,
      name: safeName,
      elo: Math.max(800, Math.min(3000, Number(elo) || 1200)),
      wins: Math.max(0, Number(wins) || 0),
      matches: Math.max(0, Number(matches) || 0),
      favoriteGame: VALID_MODES.includes(favoriteGame) ? favoriteGame : 'spades',
      region: 'LOCAL',
    };
    if (existingIdx >= 0) {
      leaderboard[existingIdx] = record;
    } else {
      leaderboard.push(record);
    }
    res.json({entries: [...leaderboard].sort((a, b) => b.elo - a.elo)});
  });

  // Clubhouse global chat
  app.get('/api/chat', (_req, res) => {
    res.json({messages: globalChat});
  });

  app.post('/api/chat', (req, res) => {
    const {sender, text} = req.body ?? {};
    const cleanText = String(text || '').trim().slice(0, 280);
    if (!cleanText) {
      res.status(400).json({error: 'Empty message.'});
      return;
    }
    globalChat.push({
      id: `gc-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
      sender: String(sender || 'Player').slice(0, 24),
      text: cleanText,
      timestamp: Date.now(),
    });
    if (globalChat.length > 60) {
      globalChat.shift();
    }
    res.json({messages: globalChat});
  });

  const BINARY_EXTENSIONS = new Set([
    '.png',
    '.jpg',
    '.jpeg',
    '.webp',
    '.gif',
    '.ico',
    '.jar',
    '.keystore',
    '.jks',
    '.woff',
    '.woff2',
    '.ttf',
    '.otf',
    '.mp3',
    '.wav',
    '.ogg',
    '.mp4',
    '.mov',
    '.webm',
    '.pdf',
    '.apk',
    '.aab',
    '.dex',
    '.so',
    '.zip',
  ]);
  const IMAGE_MEDIA_EXTENSIONS = new Set([
    '.png',
    '.jpg',
    '.jpeg',
    '.webp',
    '.gif',
    '.ico',
    '.svg',
    '.mp3',
    '.wav',
    '.ogg',
    '.ttf',
    '.otf',
    '.woff',
    '.woff2',
  ]);
  const SKIP_DIRS = new Set([
    'node_modules',
    '.git',
    'dist',
    '.expo',
    'build',
    '.gradle',
    '.aistudio',
  ]);
  const SKIP_FILES = new Set(['.env', '.env.local', 'bun.lock', 'package-lock.json']);

  const isExcludedSecretFile = (fileName: string): boolean => {
    const lower = fileName.toLowerCase();
    if (SKIP_FILES.has(lower)) return true;
    if (lower.startsWith('.env.') && lower !== '.env.example') return true;
    if (lower.endsWith('.pem') || lower.endsWith('.p12')) return true;
    return false;
  };

  const isExcludedRelPath = (relPath: string): boolean => {
    const norm = relPath.replace(/\\/g, '/').replace(/^\/+/, '');
    return norm === 'public/assets/aistudio' || norm.startsWith('public/assets/aistudio/');
  };

  const isBinaryFilePath = (fullPath: string, sample?: Buffer): boolean => {
    const ext = path.extname(fullPath).toLowerCase();
    if (BINARY_EXTENSIONS.has(ext)) return true;
    if (sample && sample.includes(0)) return true;
    return false;
  };

  // Precomputed IEEE CRC-32 lookup table (fast even for 90 MB+ archives)
  const CRC32_TABLE = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let j = 0; j < 8; j++) {
      c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    CRC32_TABLE[i] = c >>> 0;
  }

  const crc32 = (buf: Buffer): number => {
    let crc = 0xffffffff;
    for (let i = 0; i < buf.length; i++) {
      crc = CRC32_TABLE[(crc ^ buf[i]) & 0xff] ^ (crc >>> 8);
    }
    return (crc ^ 0xffffffff) >>> 0;
  };

  type BackupScope = 'full' | 'code' | 'android' | 'web' | 'assets';

  interface BackupScopeMeta {
    id: BackupScope;
    title: string;
    subtitle: string;
    filename: string;
    readmeDetails: string;
  }

  const BACKUP_SCOPE_LIST: BackupScopeMeta[] = [
    {
      id: 'full',
      title: 'Full Raw Backup',
      subtitle: 'All code, Android Kotlin, Web PWA, Expo & original art',
      filename: 'club-regale-full-backup.zip',
      readmeDetails:
        'Includes the complete project: android/, src/, public/ (icons, manifest & original art), expo/, .github/workflows/, server.ts, and root config files.',
    },
    {
      id: 'code',
      title: 'Source Code Only',
      subtitle: 'Fast phone download — Kotlin, React/TS, Server & Configs',
      filename: 'club-regale-code-only.zip',
      readmeDetails:
        'Includes all source code, Gradle scripts, GitHub workflows, Expo wrapper, and config files without large binary images or media.',
    },
    {
      id: 'android',
      title: 'Android Kotlin + Res',
      subtitle: 'Pure Jetpack Compose project, intact drawables & APK workflow',
      filename: 'club-regale-android-kotlin.zip',
      readmeDetails:
        'Includes android/ (Kotlin sources, Gradle wrapper, intact PNG/JPG drawable-nodpi assets & launcher icons) plus .github/workflows/build-android-apk.yml.',
    },
    {
      id: 'web',
      title: 'Web App + Art',
      subtitle: 'React/Vite source, server.ts, PWA icons & room/sprite media',
      filename: 'club-regale-web-app.zip',
      readmeDetails:
        'Includes src/, public/ (icons, manifest, sw.js & original art), server.ts, index.html, package.json, tsconfig.json, and vite.config.ts.',
    },
    {
      id: 'assets',
      title: 'Art & Media Only',
      subtitle: 'Every original sprite, room backdrop & app icon (Web + Android)',
      filename: 'club-regale-art-assets.zip',
      readmeDetails:
        'Includes original artwork and icons from src/assets/, public/assets/ (excluding test recordings), public/*.png|svg, and android/app/src/main/res/.',
    },
  ];

  const BACKUP_SCOPE_MAP = new Map<BackupScope, BackupScopeMeta>(
    BACKUP_SCOPE_LIST.map((m) => [m.id, m])
  );

  interface ZipStreamEntry {
    path: string;
    size: number;
    absPath?: string;
    data?: Buffer;
  }

  const sanitizeZipPath = (relPath: string): string | null => {
    const clean = relPath.replace(/\\/g, '/').replace(/^\/+/, '');
    if (!clean) return null;
    const parts = clean.split('/');
    if (parts.some((p) => !p || p === '.' || p === '..')) return null;
    return parts.join('/');
  };

  const buildBackupReadme = (meta: BackupScopeMeta, fileCount: number): Buffer => {
    const lines = [
      'CLUB REGALE — RAW MATERIAL BACKUP',
      '=================================',
      `Pack: ${meta.title} (${meta.id})`,
      `Created: ${new Date().toISOString()}`,
      `Files in pack (excluding this readme): ${fileCount}`,
      '',
      'WHAT IS INCLUDED',
      meta.readmeDetails,
      '',
      'WHAT IS EXCLUDED (to keep mobile downloads clean & safe)',
      '- Uploaded test screen recordings in public/assets/aistudio/',
      '- Generated/cached folders: node_modules/, dist/, build/, .gradle/, .expo/, .git/, .aistudio/',
      '- Local secrets & lockfiles: .env, .env.*, *.pem, *.p12, bun.lock, package-lock.json',
      '',
      'TIP',
      'All PNG/JPG/WebP assets are stored raw and uncompressed (ZIP store mode) so every image remains 100% byte-for-byte intact.',
      '',
    ];
    return Buffer.from(lines.join('\n'), 'utf-8');
  };

  const collectBackupEntries = (
    scope: BackupScope,
    includeReadme = true
  ): ZipStreamEntry[] => {
    const entries: ZipStreamEntry[] = [];
    const seen = new Set<string>();

    const addFile = (fullPath: string, relOverride?: string) => {
      const relRaw = relOverride ?? path.relative(__dirname, fullPath);
      const rel = sanitizeZipPath(relRaw);
      if (!rel || seen.has(rel) || isExcludedRelPath(rel)) return;
      let stat: fs.Stats;
      try {
        stat = fs.statSync(fullPath);
      } catch {
        return;
      }
      if (!stat.isFile()) return;
      seen.add(rel);
      entries.push({path: rel, absPath: fullPath, size: stat.size});
    };

    const matchesScope = (rel: string, fullPath: string): boolean => {
      const ext = path.extname(rel).toLowerCase();
      switch (scope) {
        case 'full':
          return true;
        case 'code': {
          if (BINARY_EXTENSIONS.has(ext)) return false;
          // Guard against non-extension binaries
          try {
            const fd = fs.openSync(fullPath, 'r');
            const probe = Buffer.alloc(Math.min(512, fs.fstatSync(fd).size));
            fs.readSync(fd, probe, 0, probe.length, 0);
            fs.closeSync(fd);
            if (probe.includes(0)) return false;
          } catch {
            return false;
          }
          return true;
        }
        case 'android':
          return rel.startsWith('android/') || rel === '.github/workflows/build-android-apk.yml';
        case 'web':
          return (
            rel.startsWith('src/') ||
            rel.startsWith('public/') ||
            rel === 'server.ts' ||
            rel === 'index.html' ||
            rel === 'package.json' ||
            rel === 'tsconfig.json' ||
            rel === 'vite.config.ts' ||
            rel === 'metadata.json' ||
            rel === 'README.md' ||
            rel === '.env.example'
          );
        case 'assets': {
          if (!IMAGE_MEDIA_EXTENSIONS.has(ext)) return false;
          return (
            rel.startsWith('src/assets/') ||
            rel.startsWith('public/assets/') ||
            (rel.startsWith('public/') && !rel.slice('public/'.length).includes('/')) ||
            rel.startsWith('android/app/src/main/res/')
          );
        }
      }
    };

    const walk = (dir: string) => {
      if (!fs.existsSync(dir)) return;
      let dirEntries: fs.Dirent[];
      try {
        dirEntries = fs.readdirSync(dir, {withFileTypes: true});
      } catch {
        return;
      }
      dirEntries.sort((a, b) => a.name.localeCompare(b.name));
      for (const entry of dirEntries) {
        const full = path.join(dir, entry.name);
        const rel = path.relative(__dirname, full).replace(/\\/g, '/');
        if (entry.isDirectory()) {
          if (SKIP_DIRS.has(entry.name) || isExcludedRelPath(rel)) continue;
          walk(full);
        } else if (entry.isFile()) {
          if (isExcludedSecretFile(entry.name) || isExcludedRelPath(rel)) continue;
          if (!matchesScope(rel, full)) continue;
          addFile(full, rel);
        }
      }
    };

    walk(__dirname);

    if (includeReadme) {
      const meta = BACKUP_SCOPE_MAP.get(scope);
      if (meta) {
        const readmeBuf = buildBackupReadme(meta, entries.length);
        entries.unshift({path: 'BACKUP_README.txt', data: readmeBuf, size: readmeBuf.length});
      }
    }

    return entries;
  };

  const computeZipTotalSize = (entries: ZipStreamEntry[]): number => {
    let total = 22; // End of central directory
    for (const entry of entries) {
      const nameLen = Buffer.byteLength(entry.path, 'utf-8');
      total += 30 + nameLen + entry.size; // local header + name + payload
      total += 46 + nameLen; // central dir header + name
    }
    return total;
  };

  const writeChunk = async (res: express.Response, chunk: Buffer): Promise<void> => {
    if (res.destroyed || res.writableEnded) return;
    const ok = res.write(chunk);
    if (!ok && !res.destroyed) {
      await once(res, 'drain');
    }
  };

  const streamUncompressedZip = async (
    req: express.Request,
    res: express.Response,
    filename: string,
    entries: ZipStreamEntry[]
  ): Promise<void> => {
    try {
      const safeFilename = filename.replace(/[^A-Za-z0-9._-]/g, '_');
      const totalZipBytes = computeZipTotalSize(entries);

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', `attachment; filename="${safeFilename}"`);
      res.setHeader('Content-Length', String(totalZipBytes));
      res.setHeader('Cache-Control', 'no-store');
      res.setHeader('X-Content-Type-Options', 'nosniff');

      let clientClosed = false;
      req.on('close', () => {
        clientClosed = true;
      });

      const centralChunks: Buffer[] = [];
      let offset = 0;

      for (const entry of entries) {
        if (clientClosed || res.destroyed) return;
        const nameBuf = Buffer.from(entry.path, 'utf-8');
        let dataBuf: Buffer;
        if (entry.data) {
          dataBuf = entry.data;
        } else if (entry.absPath) {
          dataBuf = fs.readFileSync(entry.absPath);
          if (dataBuf.length !== entry.size) {
            res.destroy(new Error(`File size changed while archiving ${entry.path}`));
            return;
          }
        } else {
          dataBuf = Buffer.alloc(0);
        }
        const crc = crc32(dataBuf);

        const localHeader = Buffer.alloc(30);
        localHeader.writeUInt32LE(0x04034b50, 0);
        localHeader.writeUInt16LE(20, 4);
        localHeader.writeUInt16LE(0x0800, 6);
        localHeader.writeUInt16LE(0, 8);
        localHeader.writeUInt16LE(0, 10);
        localHeader.writeUInt16LE(0, 12);
        localHeader.writeUInt32LE(crc, 14);
        localHeader.writeUInt32LE(dataBuf.length, 18);
        localHeader.writeUInt32LE(dataBuf.length, 22);
        localHeader.writeUInt16LE(nameBuf.length, 26);
        localHeader.writeUInt16LE(0, 28);

        await writeChunk(res, localHeader);
        await writeChunk(res, nameBuf);
        if (dataBuf.length > 0) {
          await writeChunk(res, dataBuf);
        }

        const centralHeader = Buffer.alloc(46);
        centralHeader.writeUInt32LE(0x02014b50, 0);
        centralHeader.writeUInt16LE(20, 4);
        centralHeader.writeUInt16LE(20, 6);
        centralHeader.writeUInt16LE(0x0800, 8);
        centralHeader.writeUInt16LE(0, 10);
        centralHeader.writeUInt16LE(0, 12);
        centralHeader.writeUInt16LE(0, 14);
        centralHeader.writeUInt32LE(crc, 16);
        centralHeader.writeUInt32LE(dataBuf.length, 20);
        centralHeader.writeUInt32LE(dataBuf.length, 24);
        centralHeader.writeUInt16LE(nameBuf.length, 28);
        centralHeader.writeUInt16LE(0, 30);
        centralHeader.writeUInt16LE(0, 32);
        centralHeader.writeUInt16LE(0, 34);
        centralHeader.writeUInt16LE(0, 36);
        centralHeader.writeUInt32LE(0, 38);
        centralHeader.writeUInt32LE(offset, 42);

        centralChunks.push(centralHeader, nameBuf);
        offset += localHeader.length + nameBuf.length + dataBuf.length;
      }

      if (clientClosed || res.destroyed) return;
      const centralDir = Buffer.concat(centralChunks);
      const eocd = Buffer.alloc(22);
      eocd.writeUInt32LE(0x06054b50, 0);
      eocd.writeUInt16LE(0, 4);
      eocd.writeUInt16LE(0, 6);
      eocd.writeUInt16LE(entries.length, 8);
      eocd.writeUInt16LE(entries.length, 10);
      eocd.writeUInt32LE(centralDir.length, 12);
      eocd.writeUInt32LE(offset, 16);
      eocd.writeUInt16LE(0, 20);

      await writeChunk(res, centralDir);
      await writeChunk(res, eocd);
      res.end();
    } catch (err) {
      if (!res.headersSent) {
        res.status(500).json({error: 'Failed to create backup archive.'});
      } else if (!res.destroyed) {
        res.destroy(err instanceof Error ? err : undefined);
      }
    }
  };

  // Text-only collector for the JSON code viewer in KotlinExportView (never corrupts PNGs)
  const collectAndroidFiles = (): {path: string; content: string}[] => {
    const collected: {path: string; content: string}[] = [];
    const workflowFile = path.join(__dirname, '.github', 'workflows', 'build-android-apk.yml');
    if (fs.existsSync(workflowFile)) {
      collected.push({
        path: '.github/workflows/build-android-apk.yml',
        content: fs.readFileSync(workflowFile, 'utf-8'),
      });
    }
    const androidRoot = path.join(__dirname, 'android');
    const walk = (dir: string) => {
      if (!fs.existsSync(dir)) return;
      for (const entry of fs.readdirSync(dir, {withFileTypes: true})) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
          if (entry.name === 'build' || entry.name === '.gradle') continue;
          walk(full);
        } else if (entry.isFile()) {
          if (isExcludedSecretFile(entry.name)) continue;
          if (BINARY_EXTENSIONS.has(path.extname(entry.name).toLowerCase())) continue;
          const buf = fs.readFileSync(full);
          if (isBinaryFilePath(full, buf)) continue;
          const rel = path.relative(__dirname, full).replace(/\\/g, '/');
          collected.push({path: rel, content: buf.toString('utf-8')});
        }
      }
    };
    walk(androidRoot);
    return collected;
  };

  const collectExpoFiles = (): {path: string; content: string}[] => {
    const collected: {path: string; content: string}[] = [];
    const easWorkflow = path.join(__dirname, '.github', 'workflows', 'eas-build.yml');
    if (fs.existsSync(easWorkflow)) {
      collected.push({
        path: '.github/workflows/eas-build.yml',
        content: fs.readFileSync(easWorkflow, 'utf-8'),
      });
    }
    const expoRoot = path.join(__dirname, 'expo');
    const walk = (dir: string) => {
      if (!fs.existsSync(dir)) return;
      for (const entry of fs.readdirSync(dir, {withFileTypes: true})) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
          if (entry.name === 'node_modules' || entry.name === '.expo' || entry.name === 'dist') continue;
          walk(full);
        } else if (entry.isFile()) {
          if (isExcludedSecretFile(entry.name)) continue;
          if (BINARY_EXTENSIONS.has(path.extname(entry.name).toLowerCase())) continue;
          const buf = fs.readFileSync(full);
          if (isBinaryFilePath(full, buf)) continue;
          const rel = path.relative(__dirname, full).replace(/\\/g, '/');
          collected.push({path: rel, content: buf.toString('utf-8')});
        }
      }
    };
    walk(expoRoot);
    return collected;
  };

  const collectExpoEntries = (): ZipStreamEntry[] => {
    const entries: ZipStreamEntry[] = [];
    const easWorkflow = path.join(__dirname, '.github', 'workflows', 'eas-build.yml');
    if (fs.existsSync(easWorkflow)) {
      const stat = fs.statSync(easWorkflow);
      entries.push({
        path: '.github/workflows/eas-build.yml',
        absPath: easWorkflow,
        size: stat.size,
      });
    }
    const expoRoot = path.join(__dirname, 'expo');
    const walk = (dir: string) => {
      if (!fs.existsSync(dir)) return;
      for (const entry of fs.readdirSync(dir, {withFileTypes: true})) {
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
          if (SKIP_DIRS.has(entry.name)) continue;
          walk(full);
        } else if (entry.isFile()) {
          if (isExcludedSecretFile(entry.name)) continue;
          const rel = sanitizeZipPath(path.relative(__dirname, full));
          if (!rel) continue;
          entries.push({path: rel, absPath: full, size: fs.statSync(full).size});
        }
      }
    };
    walk(expoRoot);
    return entries;
  };

  app.get('/api/android-files', (_req, res) => {
    res.json({files: collectAndroidFiles()});
  });

  app.get('/api/android-bundle', (req, res) => {
    const entries = collectBackupEntries('android', true);
    void streamUncompressedZip(req, res, 'club-regale-android-kotlin.zip', entries);
  });

  app.get('/api/expo-files', (_req, res) => {
    res.json({files: collectExpoFiles()});
  });

  app.get('/api/expo-bundle', (req, res) => {
    const entries = collectExpoEntries();
    void streamUncompressedZip(req, res, 'club-regale-expo-eas.zip', entries);
  });

  app.get('/api/project-bundle', (req, res) => {
    const entries = collectBackupEntries('full', true);
    void streamUncompressedZip(req, res, 'club-regale-full-backup.zip', entries);
  });

  app.get('/api/backup-summary', (_req, res) => {
    const packs = BACKUP_SCOPE_LIST.map((meta) => {
      const entries = collectBackupEntries(meta.id, false);
      const totalBytes = entries.reduce((sum, e) => sum + e.size, 0);
      return {
        id: meta.id,
        title: meta.title,
        subtitle: meta.subtitle,
        filename: meta.filename,
        fileCount: entries.length,
        totalBytes,
        downloadUrl: `/api/backup-bundle?scope=${encodeURIComponent(meta.id)}`,
      };
    });
    res.setHeader('Cache-Control', 'no-store');
    res.json({
      generatedAt: new Date().toISOString(),
      excludedNote:
        'Test screen recordings, build caches, node_modules, and .env secrets are automatically skipped.',
      packs,
    });
  });

  app.get('/api/backup-bundle', (req, res) => {
    const rawScope = typeof req.query['scope'] === 'string' ? req.query['scope'].trim() : 'full';
    const meta = BACKUP_SCOPE_MAP.get(rawScope as BackupScope);
    if (!meta) {
      res.status(400).json({error: 'Invalid backup scope.'});
      return;
    }
    const entries = collectBackupEntries(meta.id, true);
    void streamUncompressedZip(req, res, meta.filename, entries);
  });

  // ---------------------------------------------------------------------------
  // GitHub OAuth + One-Tap Push, Clean Old Workflows/Artifacts & Build APK
  // ---------------------------------------------------------------------------
  const STATE_TTL_MS = 10 * 60 * 1000;
  const MAX_PENDING_STATES = 1000;
  const DEVICE_TTL_MS = 15 * 60 * 1000;
  const MAX_DEVICE_PENDING = 500;
  const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
  const MAX_SESSIONS = 5000;

  const GITHUB_STATE_COOKIE = 'github_oauth_state_nonce';
  const GITHUB_SESSION_COOKIE = 'github_session';

  const BASE_COOKIE_OPTIONS = {
    httpOnly: true,
    secure: true,
    sameSite: 'none' as const,
    path: '/',
  };

  const STATE_COOKIE_BASE = {
    httpOnly: true,
    secure: true,
    sameSite: 'none' as const,
    path: '/auth/github/callback',
  };

  interface PendingOAuthState {
    nonceHash: string;
    expiresAt: number;
  }

  interface PendingDeviceAuth {
    deviceCode: string;
    expiresAt: number;
  }

  interface GitHubSessionRecord {
    accessToken: string;
    login: string;
    avatarUrl: string;
    expiresAt: number;
  }

  const globalOAuthStore = globalThis as typeof globalThis & {
    __deckhouseGhStates?: Map<string, PendingOAuthState>;
    __deckhouseGhDevicePending?: Map<string, PendingDeviceAuth>;
    __deckhouseGhSessions?: Map<string, GitHubSessionRecord>;
    __deckhouseGhActivePushes?: Set<string>;
  };

  const oauthStates = (globalOAuthStore.__deckhouseGhStates ??= new Map());
  const deviceAuthPending = (globalOAuthStore.__deckhouseGhDevicePending ??= new Map());
  const githubSessions = (globalOAuthStore.__deckhouseGhSessions ??= new Map());
  const activeGitHubPushes = (globalOAuthStore.__deckhouseGhActivePushes ??= new Set());

  const REPO_SEGMENT_RE = /^[A-Za-z0-9_.-]{1,100}$/;
  const isValidRepoSegment = (value: string): boolean =>
    REPO_SEGMENT_RE.test(value) && value !== '.' && value !== '..';

  const getAppUrl = (): string => {
    const raw = process.env['APP_URL']?.trim() || 'http://localhost:3000';
    return raw.replace(/\/+$/, '');
  };

  const getExpectedOrigin = (): string => new URL(getAppUrl()).origin;

  const isAllowedRequestOrigin = (originHeader: string | undefined): boolean =>
    Boolean(originHeader && originHeader === getExpectedOrigin());

  const getGitHubCallbackUrl = (): string => `${getAppUrl()}/auth/github/callback`;

  const sha256Hex = (value: string): string =>
    crypto.createHash('sha256').update(value, 'utf8').digest('hex');

  const createOAuthState = (): {state: string; nonce: string} => {
    const now = Date.now();
    for (const [k, v] of oauthStates.entries()) {
      if (v.expiresAt <= now) oauthStates.delete(k);
    }
    while (oauthStates.size >= MAX_PENDING_STATES) {
      const oldestKey = oauthStates.keys().next().value;
      if (!oldestKey) break;
      oauthStates.delete(oldestKey);
    }
    const state = crypto.randomBytes(32).toString('hex');
    const nonce = crypto.randomBytes(32).toString('hex');
    oauthStates.set(state, {
      nonceHash: sha256Hex(nonce),
      expiresAt: now + STATE_TTL_MS,
    });
    return {state, nonce};
  };

  const consumeOAuthState = (
    incomingState: string | undefined,
    cookieNonce: string | undefined
  ): boolean => {
    if (!incomingState || !cookieNonce) return false;
    const entry = oauthStates.get(incomingState);
    if (!entry) return false;
    oauthStates.delete(incomingState);
    if (entry.expiresAt <= Date.now()) return false;

    const expectedBuf = Buffer.from(entry.nonceHash, 'utf8');
    const actualBuf = Buffer.from(sha256Hex(cookieNonce), 'utf8');
    return (
      expectedBuf.length === actualBuf.length &&
      crypto.timingSafeEqual(expectedBuf, actualBuf)
    );
  };

  const saveGitHubSession = (
    accessToken: string,
    login: string,
    avatarUrl: string
  ): string => {
    const now = Date.now();
    for (const [k, v] of githubSessions.entries()) {
      if (v.expiresAt <= now) githubSessions.delete(k);
    }
    while (githubSessions.size >= MAX_SESSIONS) {
      const oldestKey = githubSessions.keys().next().value;
      if (!oldestKey) break;
      githubSessions.delete(oldestKey);
    }
    const sessionId = crypto.randomBytes(32).toString('hex');
    githubSessions.set(sessionId, {
      accessToken,
      login,
      avatarUrl,
      expiresAt: now + SESSION_TTL_MS,
    });
    return sessionId;
  };

  const getGitHubSessionId = (req: express.Request): string => {
    const cookieId =
      typeof req.cookies?.[GITHUB_SESSION_COOKIE] === 'string'
        ? req.cookies[GITHUB_SESSION_COOKIE].trim()
        : '';
    if (cookieId && githubSessions.has(cookieId)) {
      return cookieId;
    }
    const authHeader = typeof req.headers.authorization === 'string' ? req.headers.authorization : '';
    if (authHeader.startsWith('Bearer ')) {
      const bearerId = authHeader.slice(7).trim();
      if (bearerId && githubSessions.has(bearerId)) {
        return bearerId;
      }
    }
    return '';
  };

  const getGitHubSession = (req: express.Request): GitHubSessionRecord | null => {
    const sessionId = getGitHubSessionId(req);
    if (!sessionId) return null;
    const entry = githubSessions.get(sessionId);
    if (!entry) return null;
    if (entry.expiresAt <= Date.now()) {
      githubSessions.delete(sessionId);
      return null;
    }
    return entry;
  };

  const escapeHtml = (value: string): string =>
    value
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');

  const renderGitHubCallbackHtml = (
    success: boolean,
    errorMessage?: string,
    user?: {login: string; avatarUrl: string}
  ): string => {
    const resolvedError = errorMessage || 'GitHub authentication failed.';
    const payload = success
      ? {
          type: 'GITHUB_OAUTH_SUCCESS',
          login: user?.login || 'github',
          avatarUrl: user?.avatarUrl || '',
        }
      : {
          type: 'GITHUB_OAUTH_ERROR',
          error: resolvedError,
        };
    const safeJson = JSON.stringify(payload).replace(/</g, '\\u003c');
    const safeLogin = escapeHtml(user?.login || 'github');
    const statusText = success
      ? `Connected to GitHub as @${safeLogin}. Returning to Deckhouse…`
      : `GitHub sign-in could not be completed: ${escapeHtml(resolvedError)}`;

    return `<!doctype html>
<html>
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <title>GitHub OAuth Callback</title>
  </head>
  <body style="font-family:sans-serif;background:#061812;color:#fff;padding:24px;line-height:1.5;">
    <div style="max-width:460px;margin:24px auto;padding:20px;border-radius:14px;background:#0d2b20;border:1px solid rgba(238,210,126,0.4);">
      <p style="font-weight:700;font-size:16px;margin:0 0 8px;">${statusText}</p>
      <p style="opacity:0.8;font-size:13px;margin:0;">${
        success
          ? 'If this tab does not close automatically, switch back to your Deckhouse tab.'
          : 'You can close this tab and try again in Deckhouse (or tap "Other Browser Code").'
      }</p>
    </div>
    <script>
      (function () {
        var msg = ${safeJson};
        var ok = ${success ? 'true' : 'false'};
        if (window.opener) {
          window.opener.postMessage(msg, window.location.origin);
          window.close();
        } else if (ok) {
          window.location.href = '/';
        }
      })();
    </script>
  </body>
</html>`;
  };

  const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

  const computeGitBlobSha = (buf: Buffer): string =>
    crypto.createHash('sha1').update(`blob ${buf.length}\0`, 'utf8').update(buf).digest('hex');

  const extractGitHubMessage = (rawBody: string): string => {
    const trimmed = rawBody.trim();
    if (!trimmed) return '';
    try {
      const parsed = JSON.parse(trimmed) as {message?: unknown};
      if (typeof parsed.message === 'string' && parsed.message.trim()) {
        return parsed.message.trim().slice(0, 220);
      }
    } catch {
      // Plain text error body
    }
    return trimmed.slice(0, 220);
  };

  const isGitHubRateLimit = (status: number, headers: Headers, message: string): boolean => {
    if (status === 429) return true;
    if (status !== 403) return false;
    if (headers.get('retry-after')) return true;
    if (headers.get('x-ratelimit-remaining') === '0') return true;
    return /rate limit|abuse detection|secondary rate|too many/i.test(message);
  };

  const computeRetryDelayMs = (headers: Headers, attempt: number): number => {
    const retryAfter = headers.get('retry-after');
    if (retryAfter) {
      const seconds = Number(retryAfter);
      if (Number.isFinite(seconds) && seconds > 0) {
        return Math.min(65_000, Math.ceil(seconds * 1000) + 500);
      }
    }
    const resetEpoch = headers.get('x-ratelimit-reset');
    if (headers.get('x-ratelimit-remaining') === '0' && resetEpoch) {
      const resetMs = Number(resetEpoch) * 1000 - Date.now();
      if (Number.isFinite(resetMs) && resetMs > 0) {
        return Math.min(65_000, resetMs + 1000);
      }
    }
    return Math.min(35_000, 3000 * Math.pow(2, attempt) + Math.floor(Math.random() * 600));
  };

  const ghRequest = async (accessToken: string, apiPath: string, init?: RequestInit) => {
    const resp = await fetch(`https://api.github.com${apiPath}`, {
      ...init,
      headers: {
        Accept: 'application/vnd.github+json',
        Authorization: `Bearer ${accessToken}`,
        'X-GitHub-Api-Version': '2022-11-28',
        'User-Agent': 'Deckhouse-Builder',
        ...(init?.headers ?? {}),
      },
    });
    return resp;
  };

  interface GitHubRetryResult {
    resp: Response;
    rawBody: string;
    message: string;
    rateLimited: boolean;
  }

  const ghRequestWithRetry = async (
    accessToken: string,
    apiPath: string,
    init?: RequestInit,
    maxRetries = 4,
    cooldown?: {until: number}
  ): Promise<GitHubRetryResult> => {
    for (let attempt = 0; attempt <= maxRetries; attempt++) {
      if (cooldown && cooldown.until > Date.now()) {
        await sleep(cooldown.until - Date.now());
      }
      let resp: Response;
      try {
        resp = await ghRequest(accessToken, apiPath, init);
      } catch (err) {
        if (attempt < maxRetries) {
          await sleep(1500 * (attempt + 1));
          continue;
        }
        throw err;
      }
      if (resp.ok) {
        return {resp, rawBody: '', message: '', rateLimited: false};
      }
      const rawBody = await resp.text();
      const message = extractGitHubMessage(rawBody);
      const rateLimited = isGitHubRateLimit(resp.status, resp.headers, message);
      const transient = resp.status === 502 || resp.status === 503 || resp.status === 504;
      if ((rateLimited || transient) && attempt < maxRetries) {
        const delayMs = computeRetryDelayMs(resp.headers, attempt);
        if (rateLimited && cooldown) {
          cooldown.until = Math.max(cooldown.until, Date.now() + delayMs);
        }
        await sleep(delayMs);
        continue;
      }
      return {resp, rawBody, message, rateLimited};
    }
    throw new Error('GitHub request retries exhausted.');
  };

  interface CollectedProjectFile {
    path: string;
    content: string;
    encoding: 'utf-8' | 'base64';
    blobSha: string;
    byteLength: number;
  }

  const collectAllProjectFiles = (): CollectedProjectFile[] => {
    const out: CollectedProjectFile[] = [];
    const walk = (dir: string) => {
      for (const entry of fs.readdirSync(dir, {withFileTypes: true})) {
        if (entry.isDirectory()) {
          if (SKIP_DIRS.has(entry.name)) continue;
          const relDir = path.relative(__dirname, path.join(dir, entry.name)).replace(/\\/g, '/');
          if (relDir === 'public/assets/aistudio' || relDir.startsWith('public/assets/aistudio/')) {
            continue;
          }
          walk(path.join(dir, entry.name));
        } else if (entry.isFile()) {
          if (
            SKIP_FILES.has(entry.name) ||
            (entry.name.startsWith('.env.') && entry.name !== '.env.example')
          ) {
            continue;
          }
          const full = path.join(dir, entry.name);
          const rel = path.relative(__dirname, full).replace(/\\/g, '/');
          const ext = path.extname(entry.name).toLowerCase();
          const buf = fs.readFileSync(full);
          const blobSha = computeGitBlobSha(buf);
          let utf8Text: string | null = null;
          if (!BINARY_EXTENSIONS.has(ext) && !buf.includes(0)) {
            const decoded = buf.toString('utf-8');
            if (
              Buffer.byteLength(decoded, 'utf-8') === buf.length &&
              Buffer.from(decoded, 'utf-8').equals(buf)
            ) {
              utf8Text = decoded;
            }
          }
          if (utf8Text !== null) {
            out.push({
              path: rel,
              content: utf8Text,
              encoding: 'utf-8',
              blobSha,
              byteLength: buf.length,
            });
          } else {
            out.push({
              path: rel,
              content: buf.toString('base64'),
              encoding: 'base64',
              blobSha,
              byteLength: buf.length,
            });
          }
        }
      }
    };
    walk(__dirname);
    return out;
  };

  app.get('/api/github/session', (req, res) => {
    const session = getGitHubSession(req);
    if (!session) {
      res.json({connected: false});
      return;
    }
    res.json({
      connected: true,
      login: session.login,
      avatarUrl: session.avatarUrl,
    });
  });

  app.get('/api/github/auth-url', (req, res) => {
    const clientId = process.env['GITHUB_CLIENT_ID']?.trim();
    const clientSecret = process.env['GITHUB_CLIENT_SECRET']?.trim();
    const callbackUrl = getGitHubCallbackUrl();
    const expectedOrigin = getExpectedOrigin();

    if (!clientId || !clientSecret) {
      res.json({configured: false, callbackUrl, expectedOrigin});
      return;
    }

    const {state, nonce} = createOAuthState();
    res.cookie(GITHUB_STATE_COOKIE, nonce, {
      ...STATE_COOKIE_BASE,
      maxAge: STATE_TTL_MS,
    });

    const params = new URLSearchParams({
      client_id: clientId,
      redirect_uri: callbackUrl,
      scope: 'repo workflow',
      prompt: 'select_account',
      state,
    });
    const loginHint = typeof req.query['login'] === 'string' ? req.query['login'].trim() : '';
    if (isValidRepoSegment(loginHint)) {
      params.set('login', loginHint);
    }
    res.json({
      configured: true,
      url: `https://github.com/login/oauth/authorize?${params.toString()}`,
      callbackUrl,
      expectedOrigin,
    });
  });

  app.post('/api/github/device/start', async (req, res) => {
    if (!isAllowedRequestOrigin(req.headers.origin)) {
      res.status(403).json({
        error: `Origin mismatch (${req.headers.origin || 'none'} vs ${getExpectedOrigin()}). Open the app on ${getExpectedOrigin()}.`,
      });
      return;
    }

    const clientId = process.env['GITHUB_CLIENT_ID']?.trim();
    const callbackUrl = getGitHubCallbackUrl();
    if (!clientId) {
      res.json({configured: false, callbackUrl});
      return;
    }

    try {
      const resp = await fetch('https://github.com/login/device/code', {
        method: 'POST',
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          client_id: clientId,
          scope: 'repo workflow',
        }),
      });
      const data = (await resp.json()) as {
        device_code?: string;
        user_code?: string;
        verification_uri?: string;
        expires_in?: number;
        interval?: number;
        error?: string;
        error_description?: string;
      };
      if (!resp.ok || !data.device_code || !data.user_code) {
        res.status(400).json({
          configured: true,
          error:
            data.error_description ||
            data.error ||
            'Enable "Device Flow" in your GitHub OAuth App settings first, then try again.',
        });
        return;
      }

      const now = Date.now();
      for (const [k, v] of deviceAuthPending.entries()) {
        if (now > v.expiresAt) deviceAuthPending.delete(k);
      }
      while (deviceAuthPending.size >= MAX_DEVICE_PENDING) {
        const oldestKey = deviceAuthPending.keys().next().value;
        if (!oldestKey) break;
        deviceAuthPending.delete(oldestKey);
      }

      const pollId = crypto.randomBytes(16).toString('hex');
      deviceAuthPending.set(pollId, {
        deviceCode: data.device_code,
        expiresAt: now + Math.min(DEVICE_TTL_MS, (data.expires_in ?? 900) * 1000),
      });

      res.json({
        configured: true,
        pollId,
        userCode: data.user_code,
        verificationUri: data.verification_uri || 'https://github.com/login/device',
        interval: data.interval ?? 5,
      });
    } catch {
      res.status(500).json({configured: true, error: 'Failed requesting GitHub device code.'});
    }
  });

  app.post('/api/github/device/poll', async (req, res) => {
    if (!isAllowedRequestOrigin(req.headers.origin)) {
      res.status(403).json({
        error: `Origin mismatch (${req.headers.origin || 'none'} vs ${getExpectedOrigin()}).`,
      });
      return;
    }

    const clientId = process.env['GITHUB_CLIENT_ID']?.trim();
    const pollId = String(req.body?.pollId || '').trim();
    const pending = deviceAuthPending.get(pollId);

    if (!clientId || !pending || Date.now() > pending.expiresAt) {
      deviceAuthPending.delete(pollId);
      res.status(400).json({status: 'error', error: 'Code expired. Start a new cross-browser code.'});
      return;
    }

    try {
      const tokenRes = await fetch('https://github.com/login/oauth/access_token', {
        method: 'POST',
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          client_id: clientId,
          device_code: pending.deviceCode,
          grant_type: 'urn:ietf:params:oauth:grant-type:device_code',
        }),
      });
      const tokenJson = (await tokenRes.json()) as {
        access_token?: string;
        interval?: number;
        error?: string;
        error_description?: string;
      };

      if (tokenJson.error === 'authorization_pending' || tokenJson.error === 'slow_down') {
        res.json({
          status: tokenJson.error === 'slow_down' ? 'slow_down' : 'pending',
          interval: typeof tokenJson.interval === 'number' ? tokenJson.interval : undefined,
        });
        return;
      }
      if (!tokenRes.ok || tokenJson.error || !tokenJson.access_token) {
        deviceAuthPending.delete(pollId);
        res.json({
          status: 'error',
          error: tokenJson.error_description || tokenJson.error || 'Authorization was denied.',
        });
        return;
      }

      deviceAuthPending.delete(pollId);
      const userRes = await ghRequest(tokenJson.access_token, '/user');
      if (!userRes.ok) {
        res.status(500).json({status: 'error', error: 'Could not load GitHub profile.'});
        return;
      }
      const userJson = (await userRes.json()) as {login?: string; avatar_url?: string};
      const login = String(userJson.login || 'github-user');
      const avatarUrl = String(userJson.avatar_url || '');

      const sessionId = saveGitHubSession(tokenJson.access_token, login, avatarUrl);
      res.cookie(GITHUB_SESSION_COOKIE, sessionId, {
        ...BASE_COOKIE_OPTIONS,
        maxAge: SESSION_TTL_MS,
      });

      res.json({
        status: 'authorized',
        login,
        avatarUrl,
        sessionToken: sessionId,
      });
    } catch {
      res.status(500).json({status: 'error', error: 'Polling failed.'});
    }
  });

  app.get(['/auth/github/callback', '/auth/github/callback/'], async (req, res) => {
    const code = typeof req.query['code'] === 'string' ? req.query['code'] : undefined;
    const state = typeof req.query['state'] === 'string' ? req.query['state'] : undefined;
    const oauthErr = typeof req.query['error'] === 'string' ? req.query['error'] : undefined;
    const oauthErrDesc =
      typeof req.query['error_description'] === 'string'
        ? req.query['error_description']
        : undefined;
    const stateNonce =
      typeof req.cookies?.[GITHUB_STATE_COOKIE] === 'string'
        ? req.cookies[GITHUB_STATE_COOKIE]
        : undefined;

    res.clearCookie(GITHUB_STATE_COOKIE, STATE_COOKIE_BASE);

    if (oauthErr || !code || !consumeOAuthState(state, stateNonce)) {
      let friendlyError = oauthErrDesc || oauthErr || 'Expired or invalid GitHub login state.';
      if (oauthErr === 'access_denied') {
        friendlyError = 'GitHub sign-in was cancelled.';
      } else if (!oauthErr && !stateNonce) {
        friendlyError =
          'Your browser blocked the login state cookie in this preview frame. Tap "Other Browser Code" instead — it works without iframe cookies.';
      } else if (!oauthErr && state) {
        friendlyError = 'Sign-in link expired or was already used. Tap Connect GitHub again.';
      }

      res
        .status(400)
        .type('html')
        .send(renderGitHubCallbackHtml(false, friendlyError));
      return;
    }

    const clientId = process.env['GITHUB_CLIENT_ID']?.trim();
    const clientSecret = process.env['GITHUB_CLIENT_SECRET']?.trim();
    if (!clientId || !clientSecret) {
      res
        .status(500)
        .type('html')
        .send(
          renderGitHubCallbackHtml(false, 'GitHub OAuth credentials are not configured on the server.')
        );
      return;
    }

    try {
      const redirectUri = getGitHubCallbackUrl();
      const tokenRes = await fetch('https://github.com/login/oauth/access_token', {
        method: 'POST',
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/x-www-form-urlencoded',
        },
        body: new URLSearchParams({
          client_id: clientId,
          client_secret: clientSecret,
          code,
          redirect_uri: redirectUri,
        }),
      });
      const tokenJson = (await tokenRes.json()) as {
        access_token?: string;
        error?: string;
        error_description?: string;
      };
      if (!tokenRes.ok || !tokenJson.access_token) {
        res
          .status(400)
          .type('html')
          .send(
            renderGitHubCallbackHtml(
              false,
              tokenJson.error_description || tokenJson.error || 'GitHub token exchange failed.'
            )
          );
        return;
      }

      const userRes = await ghRequest(tokenJson.access_token, '/user');
      if (!userRes.ok) {
        res
          .status(500)
          .type('html')
          .send(renderGitHubCallbackHtml(false, 'Failed loading GitHub account profile.'));
        return;
      }
      const userJson = (await userRes.json()) as {login?: string; avatar_url?: string};
      const login = String(userJson.login || 'github-user');
      const avatarUrl = String(userJson.avatar_url || '');

      const sessionId = saveGitHubSession(tokenJson.access_token, login, avatarUrl);
      res.cookie(GITHUB_SESSION_COOKIE, sessionId, {
        ...BASE_COOKIE_OPTIONS,
        maxAge: SESSION_TTL_MS,
      });

      res
        .status(200)
        .type('html')
        .send(renderGitHubCallbackHtml(true, undefined, {login, avatarUrl}));
    } catch {
      res
        .status(500)
        .type('html')
        .send(renderGitHubCallbackHtml(false, 'Could not finish GitHub sign-in.'));
    }
  });

  app.post('/api/github/logout', (req, res) => {
    if (!isAllowedRequestOrigin(req.headers.origin)) {
      res.status(403).json({error: 'Forbidden origin'});
      return;
    }
    const cookieId =
      typeof req.cookies?.[GITHUB_SESSION_COOKIE] === 'string'
        ? req.cookies[GITHUB_SESSION_COOKIE].trim()
        : '';
    if (cookieId) {
      githubSessions.delete(cookieId);
    }
    const authHeader = typeof req.headers.authorization === 'string' ? req.headers.authorization : '';
    if (authHeader.startsWith('Bearer ')) {
      githubSessions.delete(authHeader.slice(7).trim());
    }
    res.clearCookie(GITHUB_SESSION_COOKIE, BASE_COOKIE_OPTIONS);
    res.json({ok: true});
  });

  app.post('/api/github/one-tap-build', async (req, res) => {
    if (!isAllowedRequestOrigin(req.headers.origin)) {
      res.status(403).json({error: 'Forbidden origin'});
      return;
    }
    const session = getGitHubSession(req);
    if (!session) {
      res.status(401).json({error: 'Connect GitHub first before pushing.'});
      return;
    }

    const rawOwner = String(req.body?.owner ?? 'JJJadeja').trim();
    const rawRepo = String(req.body?.repo ?? 'CardsGameHouse').trim();
    const includeEas = Boolean(req.body?.includeEas);

    if (!isValidRepoSegment(rawOwner) || !isValidRepoSegment(rawRepo)) {
      res.status(400).json({error: 'Invalid GitHub repository owner or name.'});
      return;
    }

    const pushKey = `${session.login.toLowerCase()}/${rawOwner.toLowerCase()}/${rawRepo.toLowerCase()}`;
    if (activeGitHubPushes.has(pushKey)) {
      res.status(409).json({
        error: 'A push to this repository is already in progress. Please wait for it to finish.',
      });
      return;
    }
    activeGitHubPushes.add(pushKey);

    const owner = encodeURIComponent(rawOwner);
    const repo = encodeURIComponent(rawRepo);
    const cooldown = {until: 0};

    try {
      // 1. Verify repository access and default branch
      const repoRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}`,
        undefined,
        2,
        cooldown
      );
      if (!repoRes.resp.ok) {
        if (repoRes.rateLimited) {
          res.status(429).json({
            error:
              'GitHub is temporarily rate-limiting requests. Wait about 1 minute and try again.',
          });
          return;
        }
        res.status(repoRes.resp.status).json({
          error: `Cannot access ${rawOwner}/${rawRepo} (${repoRes.resp.status}). Make sure you own or have write access to this repo.`,
          details: repoRes.message.slice(0, 240),
        });
        return;
      }
      const repoData = (await repoRes.resp.json()) as {
        default_branch?: string;
        permissions?: {push?: boolean; admin?: boolean};
      };
      if (repoData.permissions && repoData.permissions.push === false) {
        res.status(403).json({
          error: `Signed in as @${session.login}, which does not have write permission to ${rawOwner}/${rawRepo}. Sign in as @${rawOwner} (or add @${session.login} as a collaborator) and try again.`,
        });
        return;
      }
      const branch = repoData.default_branch || 'main';
      const encodedBranch = encodeURIComponent(branch);

      // 2. Delete old workflow artifacts (capped and stopping early on rate limit to save write quota)
      const MAX_CLEANUP_DELETES = 15;
      let deletedArtifacts = 0;
      let cleanupRateLimited = false;
      const artListRes = await ghRequest(
        session.accessToken,
        `/repos/${owner}/${repo}/actions/artifacts?per_page=${MAX_CLEANUP_DELETES}`
      );
      if (artListRes.ok) {
        const artJson = (await artListRes.json()) as {artifacts?: {id: number}[]};
        for (const art of (artJson.artifacts ?? []).slice(0, MAX_CLEANUP_DELETES)) {
          const delRes = await ghRequest(
            session.accessToken,
            `/repos/${owner}/${repo}/actions/artifacts/${art.id}`,
            {method: 'DELETE'}
          );
          if (delRes.ok) {
            deletedArtifacts++;
          } else {
            const msg = extractGitHubMessage(await delRes.text());
            if (isGitHubRateLimit(delRes.status, delRes.headers, msg)) {
              cleanupRateLimited = true;
              break;
            }
          }
        }
      }

      // 3. Cancel active runs & delete old workflow runs (capped, stopping early on rate limit)
      let deletedRuns = 0;
      if (!cleanupRateLimited) {
        const runsListRes = await ghRequest(
          session.accessToken,
          `/repos/${owner}/${repo}/actions/runs?per_page=${MAX_CLEANUP_DELETES}`
        );
        if (runsListRes.ok) {
          const runsJson = (await runsListRes.json()) as {
            workflow_runs?: {id: number; status: string}[];
          };
          const runs = (runsJson.workflow_runs ?? []).slice(0, MAX_CLEANUP_DELETES);
          let cancelledAny = false;
          for (const run of runs) {
            if (run.status !== 'completed') {
              const cancelRes = await ghRequest(
                session.accessToken,
                `/repos/${owner}/${repo}/actions/runs/${run.id}/cancel`,
                {method: 'POST'}
              );
              if (cancelRes.ok) {
                cancelledAny = true;
              } else {
                const msg = extractGitHubMessage(await cancelRes.text());
                if (isGitHubRateLimit(cancelRes.status, cancelRes.headers, msg)) {
                  cleanupRateLimited = true;
                  break;
                }
              }
            }
          }
          if (cancelledAny && !cleanupRateLimited) {
            await sleep(800);
          }
          if (!cleanupRateLimited) {
            for (const run of runs) {
              const delRunRes = await ghRequest(
                session.accessToken,
                `/repos/${owner}/${repo}/actions/runs/${run.id}`,
                {method: 'DELETE'}
              );
              if (delRunRes.ok) {
                deletedRuns++;
              } else {
                const msg = extractGitHubMessage(await delRunRes.text());
                if (isGitHubRateLimit(delRunRes.status, delRunRes.headers, msg)) {
                  cleanupRateLimited = true;
                  break;
                }
              }
            }
          }
        }
      }

      // 4. Ensure branch ref exists (seed empty repo if needed)
      let refRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}/git/ref/heads/${encodedBranch}`,
        undefined,
        2,
        cooldown
      );
      if (refRes.resp.status === 404 || refRes.resp.status === 409) {
        const seedRes = await ghRequestWithRetry(
          session.accessToken,
          `/repos/${owner}/${repo}/contents/README.md`,
          {
            method: 'PUT',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
              message: 'Initialize repository',
              content: Buffer.from('# CardsGameHouse\n').toString('base64'),
            }),
          },
          2,
          cooldown
        );
        if (!seedRes.resp.ok) {
          res.status(seedRes.rateLimited ? 429 : seedRes.resp.status).json({
            error: `Could not initialize branch "${branch}" on GitHub (${seedRes.resp.status})${seedRes.message ? `: ${seedRes.message}` : ''}`,
          });
          return;
        }
        refRes = await ghRequestWithRetry(
          session.accessToken,
          `/repos/${owner}/${repo}/git/ref/heads/${encodedBranch}`,
          undefined,
          2,
          cooldown
        );
      }
      if (!refRes.resp.ok) {
        res.status(refRes.rateLimited ? 429 : 500).json({
          error: `Could not read branch "${branch}" on GitHub (${refRes.resp.status})${refRes.message ? `: ${refRes.message}` : ''}`,
        });
        return;
      }
      const refData = (await refRes.resp.json()) as {object: {sha: string}};
      const baseCommitSha = refData.object.sha;

      // 5. Read existing remote tree so unchanged/duplicate blobs are never re-uploaded
      const remoteShaByPath = new Map<string, string>();
      const remoteKnownShas = new Set<string>();
      const baseCommitRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}/git/commits/${encodeURIComponent(baseCommitSha)}`,
        undefined,
        2,
        cooldown
      );
      if (baseCommitRes.resp.ok) {
        const baseCommitJson = (await baseCommitRes.resp.json()) as {tree?: {sha?: string}};
        const baseTreeSha = baseCommitJson.tree?.sha;
        if (baseTreeSha && /^[0-9a-f]{40}$/i.test(baseTreeSha)) {
          const existingTreeRes = await ghRequestWithRetry(
            session.accessToken,
            `/repos/${owner}/${repo}/git/trees/${encodeURIComponent(baseTreeSha)}?recursive=1`,
            undefined,
            2,
            cooldown
          );
          if (existingTreeRes.resp.ok) {
            const existingTreeJson = (await existingTreeRes.resp.json()) as {
              tree?: {path?: string; type?: string; sha?: string}[];
            };
            for (const item of existingTreeJson.tree ?? []) {
              if (item.type === 'blob' && item.sha && item.path) {
                remoteKnownShas.add(item.sha);
                remoteShaByPath.set(item.path, item.sha);
              }
            }
          }
        }
      }

      // 6. Diff project files, inline small UTF-8 files in the Git tree, and upload only unique new blobs
      const projectFiles = collectAllProjectFiles();
      const MAX_INLINE_FILE_BYTES = 512 * 1024;
      const MAX_INLINE_TREE_BYTES = 3 * 1024 * 1024;

      let inlineBytes = 0;
      let filesUnchanged = 0;
      let filesUploaded = 0;
      const inlinePaths = new Set<string>();
      const blobsToUpload = new Map<string, CollectedProjectFile>();

      for (const f of projectFiles) {
        if (remoteKnownShas.has(f.blobSha)) {
          if (remoteShaByPath.get(f.path) === f.blobSha) {
            filesUnchanged++;
          } else {
            filesUploaded++;
          }
          continue;
        }
        filesUploaded++;
        if (
          f.encoding === 'utf-8' &&
          f.byteLength <= MAX_INLINE_FILE_BYTES &&
          inlineBytes + f.byteLength <= MAX_INLINE_TREE_BYTES
        ) {
          inlinePaths.add(f.path);
          inlineBytes += f.byteLength;
        } else if (!blobsToUpload.has(f.blobSha)) {
          blobsToUpload.set(f.blobSha, f);
        }
      }

      const uploadedShaByLocalSha = new Map<string, string>();
      const uniqueBlobs = Array.from(blobsToUpload.values());
      const CONCURRENCY = 2;
      const BATCH_DELAY_MS = 180;

      for (let i = 0; i < uniqueBlobs.length; i += CONCURRENCY) {
        const chunk = uniqueBlobs.slice(i, i + CONCURRENCY);
        await Promise.all(
          chunk.map(async (f) => {
            const blobRes = await ghRequestWithRetry(
              session.accessToken,
              `/repos/${owner}/${repo}/git/blobs`,
              {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({content: f.content, encoding: f.encoding}),
              },
              4,
              cooldown
            );
            if (!blobRes.resp.ok) {
              if (blobRes.rateLimited) {
                throw new Error(
                  `GitHub temporarily rate-limited uploads (${blobRes.resp.status}). Wait 1 minute and tap One-Tap Push again — unchanged files are skipped automatically.`
                );
              }
              throw new Error(
                `Failed uploading ${f.path} (${blobRes.resp.status})${blobRes.message ? `: ${blobRes.message}` : ''}`
              );
            }
            const blobJson = (await blobRes.resp.json()) as {sha: string};
            uploadedShaByLocalSha.set(f.blobSha, blobJson.sha);
          })
        );
        if (i + CONCURRENCY < uniqueBlobs.length) {
          await sleep(BATCH_DELAY_MS);
        }
      }

      type TreeItem =
        | {path: string; mode: '100644'; type: 'blob'; sha: string}
        | {path: string; mode: '100644'; type: 'blob'; content: string};

      const treeItems: TreeItem[] = projectFiles.map((f) => {
        if (inlinePaths.has(f.path)) {
          return {
            path: f.path,
            mode: '100644',
            type: 'blob',
            content: f.content,
          };
        }
        const resolvedSha = remoteKnownShas.has(f.blobSha)
          ? f.blobSha
          : uploadedShaByLocalSha.get(f.blobSha);
        if (!resolvedSha) {
          throw new Error(`Missing uploaded blob reference for ${f.path}.`);
        }
        return {
          path: f.path,
          mode: '100644',
          type: 'blob',
          sha: resolvedSha,
        };
      });

      const treeRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}/git/trees`,
        {
          method: 'POST',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({tree: treeItems}),
        },
        4,
        cooldown
      );
      if (!treeRes.resp.ok) {
        res.status(treeRes.rateLimited ? 429 : treeRes.resp.status).json({
          error: treeRes.rateLimited
            ? 'GitHub temporarily rate-limited tree creation. Wait 1 minute and try again.'
            : `Failed creating Git tree on GitHub (${treeRes.resp.status})${treeRes.message ? `: ${treeRes.message}` : ''}`,
        });
        return;
      }
      const treeJson = (await treeRes.resp.json()) as {sha: string};

      const commitRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}/git/commits`,
        {
          method: 'POST',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({
            message: 'Deckhouse one-tap sync & Android APK build',
            tree: treeJson.sha,
            parents: [baseCommitSha],
          }),
        },
        4,
        cooldown
      );
      if (!commitRes.resp.ok) {
        res.status(commitRes.rateLimited ? 429 : commitRes.resp.status).json({
          error: `Failed creating Git commit on GitHub (${commitRes.resp.status})${commitRes.message ? `: ${commitRes.message}` : ''}`,
        });
        return;
      }
      const commitJson = (await commitRes.resp.json()) as {sha: string};

      const updateRefRes = await ghRequestWithRetry(
        session.accessToken,
        `/repos/${owner}/${repo}/git/refs/heads/${encodedBranch}`,
        {
          method: 'PATCH',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({sha: commitJson.sha, force: true}),
        },
        4,
        cooldown
      );
      if (!updateRefRes.resp.ok) {
        const isWorkflowScopeErr =
          updateRefRes.resp.status === 422 && /workflow/i.test(updateRefRes.message);
        res.status(updateRefRes.rateLimited ? 429 : updateRefRes.resp.status).json({
          error: isWorkflowScopeErr
            ? 'GitHub blocked updating a workflow file. Disconnect and reconnect GitHub to grant the "workflow" permission, then try again.'
            : `Failed updating branch reference on GitHub (${updateRefRes.resp.status})${updateRefRes.message ? `: ${updateRefRes.message}` : ''}`,
        });
        return;
      }

      // 7. Wait for push-triggered workflow run (only dispatch manually for non-main branches)
      let activeRun: {id: number; html_url: string; status: string; conclusion: string | null} | null =
        null;

      for (let attempt = 0; attempt < 3; attempt++) {
        await sleep(1500);
        const checkRunsRes = await ghRequest(
          session.accessToken,
          `/repos/${owner}/${repo}/actions/runs?per_page=5`
        );
        if (checkRunsRes.ok) {
          const checkJson = (await checkRunsRes.json()) as {
            workflow_runs?: {
              id: number;
              html_url: string;
              status: string;
              conclusion: string | null;
              head_sha: string;
            }[];
          };
          activeRun =
            (checkJson.workflow_runs ?? []).find((r) => r.head_sha === commitJson.sha) ?? null;
          if (activeRun) break;
        }
      }

      if (!activeRun && branch !== 'main' && branch !== 'master') {
        await ghRequest(
          session.accessToken,
          `/repos/${owner}/${repo}/actions/workflows/build-android-apk.yml/dispatches`,
          {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({ref: branch}),
          }
        );
        await sleep(1400);
        const afterDispatch = await ghRequest(
          session.accessToken,
          `/repos/${owner}/${repo}/actions/runs?per_page=3`
        );
        if (afterDispatch.ok) {
          const afterJson = (await afterDispatch.json()) as {
            workflow_runs?: {
              id: number;
              html_url: string;
              status: string;
              conclusion: string | null;
            }[];
          };
          activeRun = afterJson.workflow_runs?.[0] ?? null;
        }
      }

      if (includeEas) {
        await ghRequest(
          session.accessToken,
          `/repos/${owner}/${repo}/actions/workflows/eas-build.yml/dispatches`,
          {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({ref: branch, inputs: {platform: 'android', profile: 'preview'}}),
          }
        ).catch(() => {});
      }

      res.json({
        ok: true,
        owner: rawOwner,
        repo: rawRepo,
        branch,
        deletedArtifacts,
        deletedRuns,
        filesPushed: projectFiles.length,
        filesUploaded,
        filesUnchanged,
        commitSha: commitJson.sha,
        commitUrl: `https://github.com/${owner}/${repo}/commit/${commitJson.sha}`,
        actionsUrl: `https://github.com/${owner}/${repo}/actions`,
        run: activeRun,
      });
    } catch (err) {
      res.status(500).json({
        error: err instanceof Error ? err.message : 'GitHub sync failed.',
      });
    } finally {
      activeGitHubPushes.delete(pushKey);
    }
  });

  app.get('/api/github/status', async (req, res) => {
    const session = getGitHubSession(req);
    if (!session) {
      res.status(401).json({error: 'Connect GitHub first.'});
      return;
    }

    const rawOwner = String(req.query.owner ?? 'JJJadeja').trim();
    const rawRepo = String(req.query.repo ?? 'CardsGameHouse').trim();
    if (!isValidRepoSegment(rawOwner) || !isValidRepoSegment(rawRepo)) {
      res.status(400).json({error: 'Invalid GitHub repository owner or name.'});
      return;
    }

    const owner = encodeURIComponent(rawOwner);
    const repo = encodeURIComponent(rawRepo);

    const runsRes = await ghRequest(
      session.accessToken,
      `/repos/${owner}/${repo}/actions/runs?per_page=5`
    );
    if (!runsRes.ok) {
      res.status(runsRes.status).json({error: 'Could not read workflow status.'});
      return;
    }
    const runsJson = (await runsRes.json()) as {
      workflow_runs?: {
        id: number;
        name: string;
        status: string;
        conclusion: string | null;
        html_url: string;
        created_at: string;
      }[];
    };
    const latestRun = runsJson.workflow_runs?.[0] ?? null;
    let artifacts: {id: number; name: string; size_in_bytes: number}[] = [];
    let failedStep: string | null = null;
    let errorLog: string | null = null;

    if (latestRun) {
      const [artRes, jobsRes] = await Promise.all([
        ghRequest(session.accessToken, `/repos/${owner}/${repo}/actions/runs/${latestRun.id}/artifacts`),
        ghRequest(session.accessToken, `/repos/${owner}/${repo}/actions/runs/${latestRun.id}/jobs`),
      ]);
      if (artRes.ok) {
        const artJson = (await artRes.json()) as {
          artifacts?: {id: number; name: string; size_in_bytes: number}[];
        };
        artifacts = artJson.artifacts ?? [];
      }
      if (jobsRes.ok && latestRun.conclusion === 'failure') {
        const jobsJson = (await jobsRes.json()) as {
          jobs?: {
            id: number;
            conclusion: string | null;
            steps?: {name: string; conclusion: string | null}[];
          }[];
        };
        const failedJob =
          (jobsJson.jobs ?? []).find((j) => j.conclusion === 'failure') ?? jobsJson.jobs?.[0];
        if (failedJob) {
          failedStep =
            (failedJob.steps ?? []).find((s) => s.conclusion === 'failure')?.name ?? null;
          const logRes = await ghRequest(
            session.accessToken,
            `/repos/${owner}/${repo}/actions/jobs/${failedJob.id}/logs`,
            {redirect: 'follow'}
          );
          if (logRes.ok) {
            const rawLog = await logRes.text();
            // Strip ANSI escape codes and ISO timestamps at line start
            const cleanedLines = rawLog
              .replace(/\x1b\[[0-9;]*m/g, '')
              .split(/\r?\n/)
              .map((l) => l.replace(/^\d{4}-\d{2}-\d{2}T[\d:.]+Z\s*/, '').trimEnd())
              .filter((l) => l.length > 0);
            const focusIdx = cleanedLines.findIndex(
              (l) =>
                l.includes('FAILURE: Build failed') ||
                l.includes('* What went wrong:') ||
                /^e:\s/.test(l)
            );
            const slice =
              focusIdx >= 0
                ? cleanedLines.slice(Math.max(0, focusIdx - 10), focusIdx + 30)
                : cleanedLines.slice(-35);
            errorLog = slice.join('\n').slice(0, 3500);
          }
        }
      }
    }

    res.json({latestRun, artifacts, failedStep, errorLog});
  });

  app.get('/api/github/artifact', async (req, res) => {
    const session = getGitHubSession(req);
    if (!session) {
      res.status(401).json({error: 'Connect GitHub first.'});
      return;
    }

    const rawOwner = String(req.query.owner ?? 'JJJadeja').trim();
    const rawRepo = String(req.query.repo ?? 'CardsGameHouse').trim();
    const artifactId = Number(req.query.artifactId);

    if (
      !isValidRepoSegment(rawOwner) ||
      !isValidRepoSegment(rawRepo) ||
      !Number.isInteger(artifactId) ||
      artifactId <= 0
    ) {
      res.status(400).json({error: 'Invalid artifact request.'});
      return;
    }

    const owner = encodeURIComponent(rawOwner);
    const repo = encodeURIComponent(rawRepo);

    const artRes = await ghRequest(
      session.accessToken,
      `/repos/${owner}/${repo}/actions/artifacts/${artifactId}/zip`,
      {redirect: 'follow'}
    );
    if (!artRes.ok) {
      res.status(artRes.status).json({error: 'Artifact download failed.'});
      return;
    }
    const arrayBuf = await artRes.arrayBuffer();
    res.setHeader('Content-Type', 'application/zip');
    res.setHeader('Content-Disposition', 'attachment; filename="deckhouse-android-apk.zip"');
    res.send(Buffer.from(arrayBuf));
  });

  const httpServer = http.createServer(app);
  const isProd = process.env.NODE_ENV === 'production';
  if (!isProd) {
    const {createServer: createViteServer} = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: {server: httpServer},
        hmr: false,
        ws: false,
      },
      appType: 'spa',
    });
    // Ensure browsers and service workers never serve stale dev scripts or stale sw.js.
    app.get('/sw.js', (_req, res, next) => {
      res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate');
      next();
    });
    // Prevent Vite 8's @vite/client from opening a failing WebSocket on port 24678 when HMR is disabled.
    app.get('/@vite/client', async (_req, res, next) => {
      try {
        const transformed = await vite.transformRequest('/@vite/client');
        if (transformed?.code) {
          const safeCode = transformed.code
            .replace(/async connect\(handlers\)\s*\{/, 'async connect() { return;')
            .replace(/wsTransport\.send\(data\);/, 'if (false) wsTransport.send(data);')
            .replace(/transport\.connect\(createHMRHandler\(handleMessage\)\);/, '/* HMR disabled */');
          res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate');
          res.setHeader('Content-Type', 'application/javascript');
          res.send(safeCode);
          return;
        }
      } catch {
        // Fall through to standard Vite middleware on error.
      }
      next();
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(
      express.static(distPath, {
        setHeaders: (res, filePath) => {
          if (filePath.endsWith('.webmanifest')) {
            res.setHeader('Content-Type', 'application/manifest+json');
          }
        },
      })
    );
    app.get('/manifest.json', (_req, res) => {
      const manifestFile = path.join(distPath, 'manifest.webmanifest');
      if (fs.existsSync(manifestFile)) {
        res.setHeader('Content-Type', 'application/manifest+json');
        res.sendFile(manifestFile);
      } else {
        res.status(404).end();
      }
    });
    app.get('*', (_req, res) => {
      const indexFile = path.join(distPath, 'index.html');
      if (fs.existsSync(indexFile)) {
        res.sendFile(indexFile);
      } else {
        res.status(404).send('Build output missing. Run npm run build.');
      }
    });
  }

  const port = Number(process.env.PORT) || 3000;
  httpServer.listen(port, '0.0.0.0', () => {
    console.log(`Deckhouse server listening on http://0.0.0.0:${port}`);
  });
}

startServer();
