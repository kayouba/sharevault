import { Pipe, PipeTransform } from '@angular/core';

const UNITS = ['o', 'Ko', 'Mo', 'Go'];

@Pipe({ name: 'fileSize' })
export class FileSizePipe implements PipeTransform {
  transform(bytes: number): string {
    let value = bytes;
    let unit = 0;
    while (value >= 1024 && unit < UNITS.length - 1) {
      value /= 1024;
      unit++;
    }
    const rounded = Math.round(value * 10) / 10;
    return `${String(rounded).replace('.', ',')} ${UNITS[unit]}`;
  }
}
