// The files are read and written by the client: with a server infobase the server may be another computer.

&AtClient
Procedure OnOpen(Cancel)
	Cancel = True;
	Folder = LaunchParameter + GetPathSeparator();
	Try
		WriteJSONFile(Folder + "result.json", Run(Folder));
	Except
		WriteJSONFile(Folder + "result.json",
			New Structure("state, error", "failed", BriefErrorDescription(ErrorInfo())));
	EndTry;
	Exit(False);
EndProcedure

&AtClient
Function Run(Folder)
	Reader = New JSONReader;
	Reader.OpenFile(Folder + "job.json", "UTF-8");
	Job = ReadJSON(Reader);
	Reader.Close();
	If Job.Property("control") Then
		Return New Structure("state, differs", "checked", DiffersAtServer(Job.control));
	EndIf;
	If Job.Property("collect") Then
		Return New Structure("state, control", "collected", CollectAtServer(Job.collect));
	EndIf;
	BeginAtServer();
	Answer = New Structure("state, changed, missing, merged, control", "done", 0, New Array, 0, New Array);
	Count = Job.objects.Count();
	For Index = 0 To Count - 1 Do
		Stop = New File(Folder + "stop");
		If Stop.Exist() Then
			Answer.state = "stopped";
			Return Answer;
		EndIf;
		Item = Job.objects[Index];
		WriteJSONFile(Folder + "progress.json", New Structure("done, total, object", Index, Count, Item.name));
		Try
			Result = ChangeAtServer(Item);
		Except
			Raise Item.name + ": " + BriefErrorDescription(ErrorInfo());
		EndTry;
		Answer.changed = Answer.changed + Result.Changed;
		Answer.merged = Answer.merged + Result.Merged;
		For Each Missing In Result.Missing Do
			Answer.missing.Add(Missing);
		EndDo;
		If Result.Control <> Undefined Then
			Answer.control.Add(Result.Control);
		EndIf;
	EndDo;
	WriteJSONFile(Folder + "progress.json", New Structure("done, total, object", Count, Count, ""));
	FinishAtServer(Job);
	Return Answer;
EndFunction

&AtClient
Procedure WriteJSONFile(Name, Value)
	Writer = New JSONWriter;
	Writer.OpenFile(Name, "UTF-8", False);
	WriteJSON(Writer, Value);
	Writer.Close();
EndProcedure

&AtServer
Procedure BeginAtServer()
	FormAttributeToValue("Object").Begin();
EndProcedure

&AtServer
Function ChangeAtServer(Item)
	Return FormAttributeToValue("Object").Change(Item);
EndFunction

&AtServer
Function DiffersAtServer(Items)
	Return FormAttributeToValue("Object").Differs(Items);
EndFunction

&AtServer
Function CollectAtServer(Items)
	Return FormAttributeToValue("Object").Collect(Items);
EndFunction

&AtServer
Procedure FinishAtServer(Job)
	FormAttributeToValue("Object").Finish(Job);
EndProcedure
