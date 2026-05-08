PROMPT [support-cleanup] normalize support sample messages with question-mark placeholders

UPDATE support_message
   SET message_text = UNISTR('\4F60\597D\FF0C\6211\60F3\786E\8BA4\4E00\4E0B\FF0C\4EBA\5DE5\5BA2\670D\8FD9\8FB9\80FD\4E0D\80FD\53CA\65F6\770B\5230\6D88\606F\FF1F')
 WHERE message_id = 35
   AND conversation_id = 4
   AND message_text = '??????????,?????????????';

UPDATE support_message
   SET message_text = UNISTR('\4F60\597D\FF0C\6211\60F3\6D4B\8BD5\4E00\4E0B\FF0C\63A5\5165 AI \5BA2\670D\540E\4F1A\5982\4F55\56DE\590D\FF1F')
 WHERE message_id = 36
   AND conversation_id = 5
   AND message_text = '????????,???? AI ????????';

UPDATE support_message
   SET message_text = UNISTR('\6211\518D\8865\5145\4E00\4E0B\FF0C\4E3B\8981\60F3\786E\8BA4 AI \56DE\590D\662F\4E0D\662F\53CA\65F6\3002')
 WHERE message_id = 38
   AND conversation_id = 5
   AND message_text = '??????????,?????????';

UPDATE support_conversation
   SET last_message_preview = UNISTR('\4F60\597D\FF0C\6211\60F3\786E\8BA4\4E00\4E0B\FF0C\4EBA\5DE5\5BA2\670D\8FD9\8FB9\80FD\4E0D\80FD\53CA\65F6\770B\5230\6D88\606F\FF1F')
 WHERE conversation_id = 4
   AND last_message_preview = '??????????,?????????????';

UPDATE support_conversation
   SET last_message_preview = UNISTR('\6211\518D\8865\5145\4E00\4E0B\FF0C\4E3B\8981\60F3\786E\8BA4 AI \56DE\590D\662F\4E0D\662F\53CA\65F6\3002')
 WHERE conversation_id = 5
   AND last_message_preview = '??????????,?????????';

COMMIT;
