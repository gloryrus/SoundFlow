package com.farika.soundflow;

final class EqPresets {
 static final String[] NAMES={
  "Референс (Ровный)",
  "Глубокий бас (Sub & Punch)",
  "Студийный (Harman)",
  "Электроника / Клуб",
  "Хип-хоп / Phonk",
  "Рок / Метал",
  "Поп / Современный микс",
  "Вокал и акустика",
  "Классика / Оркестр",
  "Джаз / Тёплый аналог",
  "Подкаст / Речь",
  "Ночной (Тонкомпенсация)"
 };
 static final String[] NAMES_EN={
  "Reference (Flat)",
  "Deep Bass (Sub & Punch)",
  "Studio (Harman)",
  "Electronic / Club",
  "Hip-Hop / Phonk",
  "Rock / Metal",
  "Pop / Modern Mix",
  "Vocal & Acoustic",
  "Classical / Orchestra",
  "Jazz / Warm Analog",
  "Podcast / Speech",
  "Night (Loudness Contour)"
 };
 static final String[] DESCRIPTIONS={
  "Нейтральная студийная АЧХ без окраса",
  "Плотный саб и панч без гула в нижней середине",
  "Сбалансированная кривая Harman: объёмный низ и чистые детали",
  "Упругая бочка, широкая стереосцена и воздушный верх",
  "Акцент на 808-саб, читаемый вокал и чёткий снэйр",
  "Атака ударных и разборчивые гитары без бубнения",
  "Яркий сбалансированный микс с чистым лид-вокалом",
  "Прозрачная середина, близость голоса и естественные струнные",
  "Деликатный воздух и естественная глубина зала",
  "Мягкий аналоговый тембр и бархатные высокие без резкости",
  "Обрезка низкочастотного гула и высокая разборчивость речи",
  "Компенсация кривой равной громкости на малой громкости"
 };
 static final String[] DESCRIPTIONS_EN={
  "Neutral studio frequency response with zero coloration",
  "Tight sub-bass and punch without low-mid muddiness",
  "Balanced Harman target: full lows and clean detail",
  "Tight kick, wide stereo stage, and airy highs",
  "Focused 808 sub, clear lead vocals, and crisp snare",
  "Drum attack and articulate guitars without boxiness",
  "Bright balanced commercial mix with clear vocals",
  "Transparent mids, intimate voice, and natural strings",
  "Delicate air and natural concert hall depth",
  "Smooth analog warmth and velvety treble without harshness",
  "Low-end rumble cut and maximum voice intelligibility",
  "Fletcher-Munson loudness compensation for quiet listening"
 };
 // 10 ISO octave bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz (values in 0.01 dB).
 static final int[][] GAINS={
  {   0,    0,    0,    0,    0,    0,    0,    0,    0,    0},
  { 350,  450,  250, -100, -150,    0,  100,  150,  100,   50},
  { 200,  250,  100, -100, -100,    0,  150,  200,  150,  100},
  { 400,  350,  150, -150, -200,  -50,  150,  250,  300,  200},
  { 450,  400,  200, -150, -150,   50,  150,  200,  150,   50},
  { 200,  300,  150, -150, -200,   50,  200,  300,  250,  150},
  { 150,  200,   50, -100,  -50,  100,  200,  250,  200,  150},
  {-250, -150,  -50, -100,  100,  250,  300,  200,  150,  100},
  { 100,  100,   50,    0,  -50,    0,  100,  150,  200,  250},
  { 150,  200,  150,   50,  -50,   50,  100,   50, -100, -200},
  {-600, -450, -200, -100,  150,  300,  350,  200, -100, -300},
  { 200,  250,  100,  -50, -100,    0,  100,  150,  100, -100}
 };
 static final int[] PREAMPS={0,-200,-100,-200,-200,-150,-100,-100,-100,-100,0,-100};
 static final int[] WIDTHS={100,105,105,115,108,112,110,105,118,106,85,95};
 private static int clamp(int index){return Math.max(0,Math.min(NAMES.length-1,index));}
 static String[] localizedNames(){return L10n.ru()?NAMES:NAMES_EN;}
 static int[] gains(int index){return GAINS[clamp(index)].clone();}
 static int preamp(int index){return PREAMPS[clamp(index)];}
 static int width(int index){return WIDTHS[clamp(index)];}
 static String description(int index){return L10n.ru()?DESCRIPTIONS[clamp(index)]:DESCRIPTIONS_EN[clamp(index)];}
}
