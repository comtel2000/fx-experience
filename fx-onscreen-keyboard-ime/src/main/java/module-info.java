module fx.onscreen.keyboard.ime {
  requires fx.onscreen.keyboard.core;
  requires org.slf4j;

  exports org.comtel2000.keyboard.ime;

  provides org.comtel2000.keyboard.core.InputMethodEngine with
      org.comtel2000.keyboard.ime.KoreanHangulEngine,
      org.comtel2000.keyboard.ime.JapaneseKanaEngine,
      org.comtel2000.keyboard.ime.ChinesePinyinEngine;
}
