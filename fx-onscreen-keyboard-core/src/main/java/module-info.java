module fx.onscreen.keyboard.core {
  requires org.slf4j;

  exports org.comtel2000.keyboard.core;
  exports org.comtel2000.keyboard.model;
  exports org.comtel2000.keyboard.xml;

  uses org.comtel2000.keyboard.core.InputMethodEngine;
}
