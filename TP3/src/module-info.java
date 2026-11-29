module FoundationsF26 {
	requires javafx.controls;
	requires java.sql;
    requires java.net.http;
    requires com.google.gson;
	requires com.h2database;
	requires org.junit.jupiter.api;
	requires org.junit.jupiter.params;
	
	opens applicationMain to javafx.graphics;
	opens database to org.junit.platform.commons;
	opens guiCuratorLesson to org.junit.platform.commons;
}