#!/bin/sh

for name in add arrow_back close more_vert; do
	wget "https://raw.githubusercontent.com/google/material-design-icons/master/symbols/android/${name}/materialsymbolsrounded/${name}_24px.xml" -O "src/main/res/drawable/ic_${name}.xml"
done
